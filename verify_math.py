"""Independent rational checks against the batch calculator in classes or a released JAR."""
from fractions import Fraction as F
from itertools import product
import math
import subprocess


def reference(kind, raw, net, toughness, protection, resistance, oak, pen, k):
    # Recover layer A from the fraction left by defense alone.
    scale = 20 if kind == "physical" else 50
    net = F(net) * (1 - F(str(pen))) if net > 0 else F(net)
    factor = F(scale, scale + net) if net >= 0 else 2 - F(scale, scale - net)
    if kind == "magic" and net > 50:
        factor = F(75, 4 * net - 50)
    a = 1 / factor - 1
    if kind == "physical":
        a += F(toughness * raw, scale * (40 + raw))
    b, c = F(protection, 8), F(3 * resistance + 2 * oak, 12)
    s = a + b + c
    pairs = (s * s - a * a - b * b - c * c) / 2
    life = ((1 + s) * (k + s) + k * pairs) / (k + s)
    return a, b, c, life - 1 - s, life, F(raw, life)


def vectors():
    yield from product(["physical", "magic"], [0, 1, 20, 80, 1000],
                       [-100, -1, 0, 20, 30, 100, 1000], [0, 8, 40], [0, 8, 16, 20, 40],
                       [0, 2, 5], [0, 3, 14], [0, .5, 1], [10])
    for r, b in product(range(6), range(15)):
        yield "physical", 1000, 100, 0, 40, r, b, 0, 10
    for k in (1, 4, 6, 8, 12):
        yield "physical", 1000, 100, 0, 40, 0, 0, 0, k
    for i in range(3001):
        for p, r, b in [(0, 0, 0), (16, 0, 0), (60, 0, 0), (60, 2, 3)]:
            yield "magic", 1000, i / 10, 0, p, r, b, 0, 10


def verify(command):
    cases = list(vectors())
    payload = "".join(" ".join(map(str, x)) + "\n" for x in cases)
    result = subprocess.check_output([*command, "--batch"], input=payload.encode()).decode().splitlines()
    if result[0] != "A\tB\tC\tlink\tE\tdamage" or len(result) != len(cases) + 1:
        raise ValueError("Unexpected calculator output")
    worst = 0
    for line, args in zip(result[1:], cases):
        row = list(map(float, line.split("\t")))
        if len(row) != 6:
            raise ValueError(line)
        for value, expected in zip(row, reference(*args)):
            if not math.isclose(value, float(expected), rel_tol=1e-11, abs_tol=1e-11):
                raise AssertionError((args, value, expected))
            worst = max(worst, abs(value - float(expected)))
    print(f"Passed {len(cases):,} vectors. Maximum absolute error: {worst:.6g}")


if __name__ == "__main__":
    import sys
    from build import jdk
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python verify_math.py path/to/coco-combat.jar")
    verify([jdk("java"), "-jar", sys.argv[1]])
