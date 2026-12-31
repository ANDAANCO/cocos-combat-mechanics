# Building and checking Coco’s Combat Mechanics

[Damage formulas](README.md) · [中文公式与算例](README.zh-CN.md) · [Compiler inputs](dependencies.lock.json)

## Calculator · 只运行计算器

The calculator has no Minecraft imports. From the repository root, **JDK 17** is enough for a single calculation. Run the commands on separate lines.

只算伤害时安装 JDK 17 即可。在仓库根目录依次运行下面三行。

```sh
mkdir classes
javac --release 17 -encoding UTF-8 -d classes src/main/java/hexmedea/coco/Mitigation.java src/main/java/hexmedea/coco/Calculate.java
java -cp classes hexmedea.coco.Calculate physical 80 20 0 8 2 3
```

For the test suite and packaging, add **Python 3.10+**, standard library only. Put Java and javac on PATH or set `JAVA_HOME` to the JDK. Use `python3` instead of `python` where appropriate.

跑完整测试或打包另需 Python 3.10 以上版本，无需第三方 Python 包。设置 `JAVA_HOME` 或将 `java` 和 `javac` 加到 PATH。

```sh
python build.py test
python build.py cli
java -jar build/coco-cli.jar magic 20 20 0 0 0 0
```

- `test` runs [seven Java test programs](src/test/java/hexmedea/coco) with assertions enabled. [verify_math.py](verify_math.py) independently reconstructs the single-layer fraction and the pair sum using rational arithmetic, comparing A, B, C, link, E and damage across 40,449 cases.
- `cli` creates a calculator-only JAR. Use the [Forge release](https://github.com/ANDAANCO/cocos-combat-mechanics/releases/tag/v0.11.1) to play.
- `python verify_math.py coco-combat-0.11.1.jar` runs the numerical checks against a downloaded JAR.

`test` 会运行 7 个 Java 测试程序，并用有理数独立复算 40,449 组输入。`cli` 只打包计算器。要进游戏，请使用 Forge 发行包。可用 `python verify_math.py coco-combat-0.11.1.jar` 直接核验下载的成品。

## Batch calculations · 批量复算

In Bash or cmd.exe, redirect [the sample inputs](examples/hits.txt) to standard input.

```sh
java -jar build/coco-cli.jar --batch < examples/hits.txt
```

In PowerShell use the pipeline.

```powershell
Get-Content examples/hits.txt | java -jar build/coco-cli.jar --batch
```

Each nonblank line is a separate hit. Compare the six numeric columns with [results.tsv](examples/results.tsv). Output uses full double precision. Round only for display.

每一行对应一次独立攻击。前五行对应主页的三层防御表，最后两行对应背包截图。对照 [六列输出](examples/results.tsv) 时保留中间结果的精度，只在展示时四舍五入。

## Java API

The public core takes immutable inputs. `Defense.of` expects **effect points**, while the CLI takes **levels**. For Resistance II and Oakskin III, pass `3 * 2 + 2 * 3` effect points. `quote` has no world, inventory or health side effects.

```java
import static hexmedea.coco.Mitigation.*;

class Example {
    public static void main(String[] args) {
        var defense = Defense.of(20, 0, 8, 3 * 2 + 2 * 3);
        var hit = new Part(80, PHYSICAL, defense);
        Result result = quote(K10, hit);
        System.out.println(result.damage()); // 12.682926829268292
    }
}
```

- `new Defense(net, toughness, protection, effect, flatPen, penetration)` accepts a flat amount followed by a fraction in [0, 1]. `Defense.of` sets both to zero. `Part` also accepts three flags for bypassing A, B and C in that order.
- `group(K10, parts)` is for the components of **one** attack. With 20 toughness and zero armor, 56 protected and 24 armor-bypassing physical damage share a raw total of 80. The protected part costs 33.6 and the other costs 24. The total is 57.6. An additional 80-point magic component uses its own channel. See [MitigationTest](src/test/java/hexmedea/coco/MitigationTest.java).
- [Settlement](src/main/java/hexmedea/coco/Settlement.java) is a separate snapshot, quote and commit model for hosts. The Forge integration uses [Incoming](src/main/java/hexmedea/coco/pack/Incoming.java) and, when available, [Payment](src/main/java/hexmedea/coco/pack/Payment.java). Do not apply the same hit through both payment paths.

Java 接口的 `effect` 接收折算后的药效点数。命令行则直接填两个等级。`group` 只合并同一击的各段，按伤害通道分别计算韧性。上例的 56 点吃护甲、24 点绕甲，两段共用 80 点原始物理来伤，减伤后分别剩 33.6 和 24 点。

## Full Forge build · 编译完整模组

The release sources use Forge's **SRG** method and field names. The default build reads the exact local files in [dependencies.lock.json](dependencies.lock.json) and verifies their SHA-256 digests. The repository does not redistribute Minecraft or mod dependency binaries. The core and all tests above work without them.

完整模组使用 Forge 的 SRG 命名。默认按[锁文件](dependencies.lock.json)检查本机编译依赖的 SHA-256。仓库只提供可可的源码。完整编译需要自行准备下表文件，包括联动模组的编译接口。单独运行计算器、测试或安装发行包都不需要准备这套编译环境。

| Argument | Default directory | Contents |
|:--|:--|:--|
| `--libraries` | `deps/libraries` | Local Forge 1.20.1-47.4.20 server libraries. Preserve the relative paths in `libraries`. |
| `--mods` | `deps/mods` | Flat directory of the eight `mods` inputs. These include optional integrations compiled against Aghanim Accessories, Iron's Spells, TravelOptics, Curios, GeckoLib, Touhou Little Maid and Spice of Life. The script reads MixinExtras from the pinned Iron's Lib. |
| `--srg` | `deps/srg` | Directory containing `forge-1.20.1-47.4.20-srg.jar` from a ForgeGradle development cache, including the client classes. |

```sh
python build.py forge
python build.py compare --release coco-combat-0.11.1.jar
```

`forge` compiles all sources, runs the Java tests and writes `build/coco-combat-0.11.1.jar`. `compare` compiles into a temporary directory and checks the contents of every entry against the supplied release without overwriting it. Use the release compiler (OpenJDK 17.0.20.1) for byte comparisons. A different compiler can produce different class bytes. A matching set of entries allows ZIP container metadata to differ.

The exact historical dependency versions may be unavailable. For a compatible local development classpath, pass `--classpath` with a complete javac classpath, including MixinExtras. This replaces all locked inputs and skips their digest checks. Source and binary compatibility are your responsibility in this mode. No task downloads dependencies or starts the game.

`forge` 输出完整模组。`compare` 临时编译后逐项比对指定的成品，不覆盖它。做字节比对请使用原编译器 OpenJDK 17.0.20.1。部分历史依赖可能难以取得。使用其他兼容版本时，可通过 `--classpath` 传入包含 MixinExtras 的完整 javac 类路径。这会替代锁文件检查，需要另验兼容性。脚本不联网，不启动游戏。

## Server settings

Pass JVM properties **before** `-jar` on the server. Check the `COCO_MODE` line at startup or use `/coco` with permission level 2. The [bridge checks](src/main/java/hexmedea/coco/forge/Bridges.java) inspect available interfaces at startup.

| Property | Behavior |
|:--|:--|
| `-Dcoco.mode=auto` | Default. Apply K10. Enable integrated payments only when the required Aghanim and Iron's Spells hooks are present. |
| `-Dcoco.mode=vanilla` | Keep K10, let the host manage resource payments. |
| `-Dcoco.mode=shadow` | Log a preview during the hurt event. Later listeners can still change or cancel the hit. |
| `-Dcoco.mode=off` | Leave damage calculation to the host. The separate toggles below have their own settings. |
| `-Dcoco.mobResistance=false` | Disable the non-player armor conversion. |
| `-Dcoco.stats=false` | Suspend fixed bonuses from Strength, Agility and Intelligence. |
| `-Dcoco.guard=false` | Disable the three saves at one durability. |
| `-Dcoco.panel=false` | Disable net armor synchronization. The inventory can still show raw values. |
| `-Dcoco.wear=0.25` | Default fractional wear per eligible piece. Zero disables this accumulation. |

服务端的 JVM 参数写在 `-jar` 之前。`auto` 默认启用 K10，联动条件满足时一并处理屏障和延期。`vanilla` 仍使用 K10，资源扣除交给原流程。`shadow` 在受击事件中记录预演值，`off` 沿用原伤害结算。三属性、免碎、净护甲同步和非玩家换算各有独立开关。

The three attributes start at zero. Gear or other integrations supply points. With both Touhou Little Maid and Spice of Life: Carrot Edition, each maid tracks foods separately and gains three times the player's health bonus per milestone. This feature is independent of the damage mode.

三属性初始为零，由装备或其他联动提供点数。车万女仆和生活调味料胡萝卜版同时加载时，每位女仆独立记录食物，每档获得玩家三倍的生命上限成长。此功能独立于伤害模式。
