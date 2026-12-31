<img align="right" src="docs/icon.png" width="86" alt="Coco's enchanted chestplate">

# Coco’s Combat Mechanics

**[Download JAR · 0.11.1 Beta](https://github.com/ANDAANCO/cocos-combat-mechanics/releases/download/v0.11.1/coco-combat-0.11.1.jar)** · [简体中文](README.zh-CN.md) · [Release notes](https://github.com/ANDAANCO/cocos-combat-mechanics/releases/tag/v0.11.1) · [Build from source](BUILD.md) · [MIT](LICENSE)

**Minecraft 1.20.1 · Forge 47.x · Java 17** | Server-side damage calculation with an in-inventory preview and a standalone Java calculator.

With 20 armor, an 80-point melee hit deals **40** damage. Add 8 matching Protection points and the same hit deals **20.87**. With Resistance II and Oakskin III it drops to **12.68**. Where does that last number come from?

## One hit, three layers

The engine gives each applicable defense a score. A score of 1 in any one layer halves damage on its own. The scores interact **before** any barrier or absorption is spent.

| Layer | What it measures | How to get 1 point |
|:--|:--|:--|
| **A · Defense against this attack** | Armor and toughness for physical damage, magic resistance for spells | 20 armor at zero toughness **or** 50 magic resistance |
| **B · Enchantments** | Only Protection points that match the damage source | 8 matching points |
| **C · Effects** | Resistance and Oakskin share this layer | Resistance II and Oakskin III give $(3\times2+2\times3)/12=1$ |

### The K10 formula

For one damage component of size $D$, let $S=A+B+C$. The multiplier $E$ tells you how much raw damage one point of health can absorb against this hit.

$$
L = \frac{AB+BC+CA}{1+S/10},\qquad
E = 1+S+L,\qquad
D_{\mathrm{taken}} = \frac{D}{E}
$$

The calculator calls $L$ **link**. Each pair of layers contributes once. The 10 in the denominator is the default coupling constant $K$. The fraction of the hit prevented is $1-1/E$.

| Same incoming hit, zero toughness | A | B | C | Link | E | Taken out of 80 |
|:--|--:|--:|--:|--:|--:|--:|
| No defenses | 0 | 0 | 0 | 0 | 1 | 80.00 |
| 20 armor | 1 | 0 | 0 | 0 | 2 | 40.00 |
| Add 8 Protection | 1 | 1 | 0 | 0.8333 | 3.8333 | 20.87 |
| Add Resistance II and Oakskin III | 1 | 1 | 1 | 2.3077 | 6.3077 | **12.68** |
| 60 armor alone | 3 | 0 | 0 | 0 | 4 | 20.00 |

The last two rows have the same **total score** of 3. With three equal layers, $L=3/1.3$ and $80/E=12.6829$. With all three points in armor, there is no pair to link. The gear needed to reach those scores depends on the modpack.

For a fixed positive sum, the identity $AB+BC+CA=(S^2-A^2-B^2-C^2)/2$ explains why evenly spread scores give the largest bonus. If all three scores grow together as $x$, the link becomes $3x^2/(1+0.3x)$. At high values it grows roughly like $10x$. At $x=5$, addition gives **16×**, K10 gives **46×**, and independent multiplication gives **216×**.

![Effective health against three equal defense scores and the K10 equation](docs/k10.jpg)

The chart uses nonnegative inputs. Its damage figure is the amount **before** absorption and other payment mechanics. [Read the implementation](src/main/java/hexmedea/coco/Mitigation.java) · [Boundary tests](src/test/java/hexmedea/coco/MitigationTest.java)

## Computing the scores

### A · Choose a channel, then apply penetration

Start with the net armor or magic resistance $n$ after target-side modifiers. For positive $n$, use $y=\max(0,n-f)(1-p)$, with flat penetration $f$ first and fractional penetration $p$ second. For $n\leq0$, use $y=n$. The Java API supports both penetration inputs. The CLI exposes only $p$.

| Channel | Score for $y\geq0$ | Worked example |
|:--|:--|:--|
| Physical | $U=T H/(H+40)$, then $A=(y+U)/20$ | At 10 toughness, a 40-point hit adds 5 armor. A 120-point hit adds 7.5. |
| Magic | $A=y/50+\max(0,y-50)/30$ | At 200 resistance, $A=4+5=9$. A 1,000-point spell leaves 100 damage with B and C at zero. |

$T$ is toughness. $H$ is the raw total for this channel within one hit. For an ordinary single hit, $H=D$. Magic gets no toughness. Only the portion of magic resistance above 50 earns the extra term. With 75% penetration, 200 becomes 50 before the formula runs, so the same spell deals 500.

**Negative defense.** When $y<0$, use $A=y/(q-2y)+U/q$ with $q=20$ for physical or $q=50$ and $U=0$ for magic. At −20 armor with no other modifiers, $A=-1/3$, so a 100-point hit deals 150. Bypassing A skips both vulnerability from negative defense and toughness. Individual attacks can bypass B or C separately.

### Where magic resistance comes from

For a player with stable armor $P$, other general resistance points $G$ and active Intelligence $I$,

$$
M_{\mathrm{general}}=\min(50,2.5P)+G+0.3I
$$

- Base armor, permanent growth and equipped gear count. Temporary armor changes and ally armor auras leave $P$ alone. Direct magic-resistance changes still apply.
- Only the player's armor contribution caps at 50. With 30 armor, 30 other resistance and 100 Intelligence, the result is **110**. Matching school bonuses can add more for a specific spell. The inventory preview uses general resistance.
- A diamond chestplate supplies 8 armor → 20 resistance → $A=0.4$. A 20-point spell leaves **14.29** damage, assuming no other modifiers.
- **Non-player living entities** use their current native magic damage fraction $F$ and take $F\cdot20/(20+P)$ of the input at this stage. With 20 armor and 25% native reduction, $0.75\times20/40=0.375$. There is no player cap here. Other systems still handle Protection, effects and absorption for these entities.

[Armor sources](src/main/java/hexmedea/coco/forge/StableArmor.java) · [Player resistance](src/main/java/hexmedea/coco/forge/PlayerStats.java) · [Schools](src/main/java/hexmedea/coco/pack/Spells.java) · [Non-player conversion](src/main/java/hexmedea/coco/BirthResistance.java)

### B · Matching Protection

$B=\mathrm{EPF}/8$, where EPF is the sum of applicable enchantment protection points. A fire-only bonus does nothing for an ordinary melee hit. The player formula uses the matching points above 20 as well.

### C · Sustained effects

$C=(3R+2O)/12$, where $R$ and $O$ are the levels of Resistance and Oakskin. Use 0 for a missing effect and 1 for level I. Oakskin requires the corresponding spell integration in game. Resistance V alone gives $C=1.25$, so 100 damage becomes **44.44**.

## From reduced damage to health loss

1. [Incoming](src/main/java/hexmedea/coco/pack/Incoming.java) identifies physical and magical components and checks bypass flags. [Mitigation.group](src/main/java/hexmedea/coco/Mitigation.java) uses a shared channel total for toughness when one hit is split into pieces. Calculate each piece, then add the results.
2. [Sheet.hit](src/main/java/hexmedea/coco/Sheet.java) shows a neutral melee hit and a school-neutral spell of the same size. This is where the inventory preview stops. A specific attack can have penetration, bypasses or conditional effects.
3. In the [standard Forge path](src/main/java/hexmedea/coco/mixin/PlayerDefenseMixin.java), Minecraft handles absorption and Forge damage callbacks. Armor wear uses exposed damage for eligible hits.
4. With a compatible [payment integration](src/main/java/hexmedea/coco/pack/Payment.java), the accepted hit spends matching physical or magical barriers first, then absorption, then the shared barrier. Conditional equipment effects run next. Wear is calculated before [delayed damage](src/main/java/hexmedea/coco/pack/Debts.java). Only the immediate balance reaches health now.

For example, an accepted 15-point physical balance can spend 4 physical barrier points, 3 absorption and 2 shared barrier points. That leaves 6. At the default wear rate each eligible piece accrues $6\times0.25=1.5$ wear if the whole hit wears armor. With zero prior carry, 1 goes to the item's durability rules and 0.5 carries forward. [Wear](src/main/java/hexmedea/coco/Wear.java) can save a worn piece at 1 durability three times. A full repair restores the three saves.

## Try the exact numbers

Download [the same JAR used by Forge](https://github.com/ANDAANCO/cocos-combat-mechanics/releases/download/v0.11.1/coco-combat-0.11.1.jar). Java 17 runs the calculator without Minecraft.

```sh
java -jar coco-combat-0.11.1.jar physical 80 20 0 8 2 3
java -jar coco-combat-0.11.1.jar magic 20 20 0 0 0 0
```

```text
physical|magic raw netDefense toughness protection resistanceLevel oakskinLevel [penetration [K]]
```

In `magic` mode, pass the **total magic resistance in points** as `netDefense`. Enter `0.25` for 25% penetration. The first command prints the following.

```text
A=1.000000 B=1.000000 C=1.000000 link=2.307692 E=6.307692 damage=12.68292683 remaining=0.1585365854
```

[20 batch inputs](examples/hits.txt) · [Expected output](examples/results.tsv) · [Build, verification and Java API](BUILD.md)

## In game

Install the JAR in `mods/` on Forge 47.x (tested with 47.4.20). No other mod is required to play. For multiplayer, install it on both sides for the synchronized inventory panel. English and Simplified Chinese are included.

Open **Inventory → Combat → Overview**. Change the hit size with the arrows or scroll wheel. **Guide** explains the rules. The last two batch inputs reproduce the screenshot's 100-point previews of **8.121 melee** and **22.435 magic** damage.

![Combat stats and Mechanics Guide side by side](docs/inventory.jpg)

The server enables damage changes by default. `/cocoarmor` and `/cocostats` inspect your character. With permission level 2, `/coco` shows active integrations and accepts the same arguments as the calculator. [Server flags and optional integrations](BUILD.md#server-settings) · [CurseForge project](https://www.curseforge.com/minecraft/mc-mods/cocos-combat-mechanics)
