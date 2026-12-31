"""Offline build for Coco's Combat Mechanics. See BUILD.md for the two classpaths."""
import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent
MAIN = ROOT / "src/main/java"
CORE = MAIN / "hexmedea/coco"
TEST = ROOT / "src/test/java"
OUT = ROOT / "build"
VERSION = "0.11.1"
ENTRY = "hexmedea.coco.Calculate"


def jdk(tool):
    home = os.getenv("JAVA_HOME")
    return str(Path(home) / "bin" / tool) if home else tool


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def forge_path(args, tmp):
    if args.classpath:
        return args.classpath
    pins = json.loads((ROOT / "dependencies.lock.json").read_bytes())
    files = []
    for key, folder in (("libraries", args.libraries), ("mods", args.mods), ("srg", args.srg)):
        for name, digest in pins[key].items():
            path = folder / name
            if not path.is_file() or sha(path) != digest:
                raise SystemExit(f"Missing or changed {path}. See BUILD.md for the compile classpath.")
            files.append(path)
            if name.startswith("irons_lib-"):
                with zipfile.ZipFile(path) as lib:
                    nested = lib.read("META-INF/jarjar/mixinextras-forge-0.5.5.jar")
                with zipfile.ZipFile(io.BytesIO(nested)) as wrapper:
                    api = tmp / "MixinExtras.jar"
                    api.write_bytes(wrapper.read("META-INF/jars/MixinExtras-0.5.5.jar"))
                    files.append(api)
    return os.pathsep.join(map(str, files))


def compile_java(sources, output, classpath):
    output.mkdir()
    subprocess.run([jdk("javac"), "-J-XX:-UsePerfData", "-J-Dfile.encoding=UTF-8",
                    "--release", "17", "-proc:none", "-encoding", "UTF-8",
                    "-classpath", classpath, "-d", output, *sorted(sources)], check=True)


def run_tests(classes, tmp):
    tests = tmp / "tests"
    sources = sorted(TEST.rglob("*.java"))
    compile_java(sources, tests, str(classes))
    runs = sorted(tests.rglob("*Test.class"))
    if not runs:
        raise SystemExit("No test classes found")
    for test in runs:
        name = ".".join(test.relative_to(tests).with_suffix("").parts)
        subprocess.run([jdk("java"), "-ea", "-cp", f"{classes}{os.pathsep}{tests}", name], check=True)
    print(f"Passed {len(runs)} Java test programs", flush=True)


def entries(classes, forge):
    manifest = ["Manifest-Version: 1.0", f"Main-Class: {ENTRY}", f"Implementation-Version: {VERSION}"]
    if forge:
        manifest.append("MixinConfigs: coco_combat.mixins.json")
    yield "META-INF/MANIFEST.MF", ("\r\n".join(manifest) + "\r\n\r\n").encode()
    dirs = [classes]
    if forge:
        dirs.append(ROOT / "src/main/resources")
    for folder in dirs:
        for path in sorted(folder.rglob("*")):
            if path.is_file():
                yield path.relative_to(folder).as_posix(), path.read_bytes()
    yield "LICENSE", (ROOT / "LICENSE").read_bytes()


def compare(release, files):
    with zipfile.ZipFile(release) as jar:
        expected = set(jar.namelist())
        if len(expected) != len(jar.namelist()):
            raise SystemExit("Duplicate archive entries")
        count = 0
        for name, data in files:
            if name not in expected or jar.read(name) != data:
                raise SystemExit(f"Release mismatch: {name}")
            expected.remove(name)
            count += 1
        if expected:
            raise SystemExit(f"Extra release entries: {sorted(expected)}")
    print(f"All {count} entries match {release.name} byte for byte")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("task", choices=["test", "cli", "forge", "compare"])
    parser.add_argument("--release", type=Path, help="reference Forge JAR for compare")
    parser.add_argument("--libraries", type=Path, default=ROOT / "deps/libraries")
    parser.add_argument("--mods", type=Path, default=ROOT / "deps/mods")
    parser.add_argument("--srg", type=Path, default=ROOT / "deps/srg")
    parser.add_argument("--classpath", help="complete custom Forge compile classpath instead of pins")
    args = parser.parse_args()
    if args.task == "compare" and not args.release:
        parser.error("compare needs --release PATH")
    forge = args.task in ("forge", "compare")
    OUT.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as work:
        tmp = Path(work)
        classes = tmp / "classes"
        if forge:
            sources = MAIN.rglob("*.java")
            cp = forge_path(args, tmp)
        else:
            sources = [*CORE.glob("*.java"), CORE / "client/Catalog.java", CORE / "client/Guide.java"]
            cp = str(tmp)
        compile_java(sources, classes, cp)
        run_tests(classes, tmp)
        if args.task == "test":
            from verify_math import verify
            verify([jdk("java"), "-cp", str(classes), ENTRY])
            return
        files = entries(classes, forge)
        if args.task == "compare":
            compare(args.release, files)
            return
        name = f"coco-combat-{VERSION}.jar" if forge else "coco-cli.jar"
        path = tmp / name
        with zipfile.ZipFile(path, "w") as z:
            for key, value in files:
                comp = zipfile.ZIP_STORED if key == "META-INF/MANIFEST.MF" else zipfile.ZIP_DEFLATED
                z.writestr(zipfile.ZipInfo(key), value, compress_type=comp)
        path.replace(OUT / name)
        print(sha(OUT / name), OUT / name)


if __name__ == "__main__":
    main()
