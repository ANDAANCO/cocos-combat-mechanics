package hexmedea.coco.client;

import hexmedea.coco.Sheet;
import hexmedea.coco.Wear;
import java.util.function.BiFunction;

/** Each topic has a title, two short rules and a worked example. */
final class Guide {
    private Guide() {}
    record Topic(String label,int icon) {}
    static final Topic[] TOPICS={
        new Topic("试算",3), new Topic("护甲",8), new Topic("魔抗",5), new Topic("保护",10),
        new Topic("药效",11), new Topic("结算",12), new Topic("耐久",13), new Topic("三属性",6)
    };
    private static final String[] KEYS={
        "calc", "armor", "magic", "protection", "effects", "payment", "wear", "stats"
    };

    static String topicKey(int index) {
        return "coco_combat.guide.topic." + KEYS[index];
    }

    static String[] page(int topic, Sheet sheet) {
        double wear=sheet==null ? Wear.DEFAULT_RATE : sheet.values().getOrDefault("wear",Wear.DEFAULT_RATE);
        return switch (topic) {
            case 1 -> new String[]{"护甲与韧性",
                "护甲抵挡物理伤害。只算护甲时，20 点能挡下一半。削甲可让护甲降到负数，使部分物理攻击更疼。",
                "穿透只削弱正护甲。单次物理伤害越高，韧性折算出的额外护甲越多。总览按整次来伤计算。",
                "一击 40 点时，10 韧性抵 5 点护甲。一击 120 点时，同样的韧性抵 7.5 点。"};
            case 2 -> new String[]{"通用魔抗与学派魔抗",
                "每点常驻护甲提供 2.5 点通用魔抗，最多提供 50 点。临时加甲和减甲不影响魔抗。",
                "智力和装备魔抗还能继续叠加。总览按通用魔抗试算，法术另计对应的学派魔抗。",
                "只算魔抗时，75 点能减伤 70%，200 点能减伤 90%。继续提高魔抗仍然有效。"};
            case 3 -> new String[]{"保护附魔",
                "每次受击，只合计能抵挡这次伤害的保护点数。火焰保护、爆炸保护等各有适用范围。",
                "保护与护甲或魔抗可以一起生效。总览的两项保护分别按普通近战和无学派魔法读取。",
                "只有 8 点匹配的保护时，40 点来伤还剩 20 点。攻击若绕过保护，这一层就不参与计算。"};
            case 4 -> new String[]{"抗性提升与树皮术",
                "抗性提升每级加 3 点，树皮术每级加 2 点。两种药效先加在一起，再计算一次减伤。",
                "只算药效时，12 点能挡下一半。药效结束后，数值页会随之更新。部分攻击能绕过这一层。",
                "抗性提升 II 加 6 点，树皮术 III 加 6 点。两者合计 12 点，单独能把 80 点来伤降到 40 点。"};
            case 5 -> new String[]{"减伤后怎样扣血",
                "一击同时包含物理和魔法伤害时，分别减伤再相加。若有屏障，先扣专用屏障，再扣吸收生命和通用屏障。",
                "部分装备能抵扣剩余伤害，也有些效果会推迟扣血。总览只算到屏障生效之前。",
                "减伤后还剩 15 点，专用屏障抵 5 点，吸收生命抵 4 点。若没有别的效果，这次扣 6 点生命。"};
            case 6 -> new String[]{"护甲磨损与免碎",
                "攻击能磨损护甲时，用屏障和装备抵扣后、延期前的伤害计算磨损。每件护甲单独累计小数，满 1 点再算耐久附魔。",
                "一件护甲即将损坏时，可保留 1 点耐久，最多免碎 3 次。每次修满都能恢复 3 次机会。只修一部分会保留剩余次数。",
                "按"+(sheet!=null && sheet.values().containsKey("wear") ? "当前":"默认")+"系数 "+Sheet.number(wear)+
                    "，抵扣后还剩 8 点伤害，每件符合条件的护甲累计 "+Sheet.number(8*wear)+" 点磨损。"};
            case 7 -> new String[]{"力量、敏捷和智力",
                "三项初始均为 0。先算原有倍率，再加固定值。每 10 点力量加 10 点生命上限、每秒 0.1 点回血和 0.1 点攻击力。",
                "每 10 点敏捷加 2 点护甲、0.1 点攻速和 0.0003 点移速属性值。",
                "每 10 点智力加 60 点法力上限、3 点魔抗和 1 个百分点通用法强。提高上限时，当前生命和法力不变。"};
            default -> new String[]{"看懂一次来伤",
                "在总览用箭头或滚轮调整伤害。两栏分别试算同样强度的物理攻击和魔法攻击。结果不计穿透、绕过、易伤、屏障和延期扣血。",
                "护甲或魔抗、保护、药效会联动。各层的减伤比例不能直接相加。减伤为负时，受到的伤害会增加。",
                "只有 20 点护甲时，100 点物理伤害还剩 50 点。再加 8 点保护，还剩约 26.09 点。"};
        };
    }

    static String[] page(int topic, Sheet sheet, BiFunction<String, Object[], String> tr) {
        String id = KEYS[topic];
        if (topic == 6) {
            double wear = sheet == null ? Wear.DEFAULT_RATE : sheet.values().getOrDefault("wear", Wear.DEFAULT_RATE);
            boolean current = sheet != null && sheet.values().containsKey("wear");
            String mode = tr.apply(current ? "coco_combat.guide.wear.current" : "coco_combat.guide.wear.default", new Object[0]);
            return new String[]{
                tr.apply("coco_combat.guide." + id + ".title", new Object[0]),
                tr.apply("coco_combat.guide." + id + ".p1", new Object[0]),
                tr.apply("coco_combat.guide." + id + ".p2", new Object[0]),
                tr.apply("coco_combat.guide." + id + ".p3", new Object[]{mode, Sheet.number(wear), Sheet.number(8 * wear)})
            };
        }
        return new String[]{
            tr.apply("coco_combat.guide." + id + ".title", new Object[0]),
            tr.apply("coco_combat.guide." + id + ".p1", new Object[0]),
            tr.apply("coco_combat.guide." + id + ".p2", new Object[0]),
            tr.apply("coco_combat.guide." + id + ".p3", new Object[0])
        };
    }
}
