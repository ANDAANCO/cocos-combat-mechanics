package hexmedea.coco.client;

import hexmedea.coco.Sheet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Listing metadata only. No registration or dependency on any provider of the attributes. */
final class Catalog {
    private Catalog() {}
    static final int COMBAT=1, SPELL=2, SCHOOL=3, ACCESSORY=4, GEAR=5, OTHER=6;
    private enum Unit { VALUE, RATE, BONUS, POINTS }
    record Row(String id, String name, String text) {}
    private record Entry(int section, String name, Unit unit) {}
    private static final Map<String,Entry> entries = new LinkedHashMap<>();

    private static void group(int section, String namespace, Unit unit, String... fields) {
        for (String field : fields) {
            int split = field.indexOf('=');
            entries.put(namespace+":"+field.substring(0,split),new Entry(section,field.substring(split+1),unit));
        }
    }

    static {
        group(COMBAT,"coco_combat",Unit.VALUE,"strength=力量","agility=敏捷","intelligence=智力");
        group(COMBAT,"minecraft",Unit.VALUE,"generic.attack_damage=攻击伤害","generic.attack_speed=攻击速度",
            "generic.attack_knockback=攻击击退","generic.knockback_resistance=击退抗性",
            "generic.max_health=生命上限","generic.armor=属性护甲","generic.armor_toughness=属性韧性");
        group(COMBAT,"forge",Unit.VALUE,"entity_reach=攻击距离");
        group(COMBAT,"irons_lib",Unit.BONUS,"crit_damage=暴伤加成","dodge_chance=闪避几率",
            "arrow_damage=箭矢增伤","projectile_damage=弹射物增伤","healing_received=受治疗加成");
        group(COMBAT,"irons_lib",Unit.VALUE,"armor_pierce=护甲穿透");
        group(COMBAT,"cataclysm",Unit.VALUE,"additional_critical_damage=额外暴伤","charge_time=蓄力时间","nature_heal=自然恢复");
        group(COMBAT,"primal",Unit.RATE,"reflected_damage=反射伤害");
        group(COMBAT,"aghanim_accessories",Unit.VALUE,"negative_armor=负甲深度");
        group(SPELL,"irons_spellbooks",Unit.RATE,"spell_power=通用法强","mana_regen=法力恢复",
            "casting_movespeed=施法移速","summon_damage=召唤伤害");
        group(SPELL,"irons_spellbooks",Unit.VALUE,"max_mana=法力上限");
        group(SPELL,"irons_spellbooks",Unit.POINTS,"spell_resist=魔抗点数");
        group(SPELL,"irons_spellbooks",Unit.BONUS,"cast_time_reduction=吟唱缩减","cooldown_reduction=冷却缩减");
        group(SPELL,"spell_reaction",Unit.RATE,"spell_reaction_mastery=反应精通","spell_reaction_cooldown=反应冷却");
        for (String pair : List.of("fire 炽焰","ice 冰霜","lightning 雷霆","holy 神圣","ender 末影",
                "blood 猩红","evocation 唤魔","nature 自然","eldritch 邪术","wind 风系")) {
            var parts = pair.split(" ");
            String ns = parts[0].equals("wind") ? "wind_spellbooks" : "irons_spellbooks";
            group(SCHOOL,ns,Unit.RATE,parts[0]+"_spell_power="+parts[1]+"法强");
            group(SCHOOL,ns,Unit.POINTS,parts[0]+"_magic_resist="+parts[1]+"魔抗");
        }
        group(SCHOOL,"aghanim_fireworks",Unit.RATE,"fireworks_spell_power=烟花法强");
        group(SCHOOL,"aghanim_fireworks",Unit.POINTS,"fireworks_magic_resist=烟花魔抗");
        group(SCHOOL,"traveloptics",Unit.RATE,"aqua_spell_power=源流法强");
        group(SCHOOL,"traveloptics",Unit.POINTS,"aqua_magic_resist=源流魔抗");
        group(ACCESSORY,"aghanim_l2",Unit.RATE,"health_regeneration=生命回复","mana_regeneration=法力回复",
            "critical_chance=暴击几率","armor_penetration=护甲穿透","lifesteal=攻击吸血",
            "spell_lifesteal=法术吸血","cooldown_reduction=冷却缩减","healing_power=治疗增幅","tenacity=状态抗性");
        group(OTHER,"minecraft",Unit.VALUE,"generic.movement_speed=移动速度","generic.luck=幸运");
        group(OTHER,"forge",Unit.VALUE,"block_reach=交互距离","step_height_addition=迈步加高",
            "entity_gravity=重力","nametag_distance=名牌距离");
        group(OTHER,"forge",Unit.RATE,"swim_speed=游泳速度");
        group(OTHER,"caelus",Unit.VALUE,"fall_flying=鞘翅飞行");
        group(OTHER,"irons_lib",Unit.BONUS,"mining_speed=挖掘加速","experience_gained=经验加成");
        group(OTHER,"cataclysm",Unit.VALUE,"eat_speed=进食速度");
        group(OTHER,"ftbultimine",Unit.VALUE,"max_blocks_modifier=连锁上限","cooldown_modifier=连锁冷却",
            "exhaustion_modifier=连锁饥饿","experience_modifier=连锁经验");
    }

    static int sections(Sheet sheet) {
        int mask = 1 | 1<<GEAR;
        if (sheet!=null) for (String key : sheet.values().keySet()) {
            if (!key.contains(":")) continue;
            Entry entry = entries.get(key);
            mask |= 1 << (entry==null ? OTHER:entry.section);
        }
        return mask;
    }

    static List<Row> rows(Sheet sheet, int section, Function<String,String> fallback) {
        return rows(sheet, section, fallback, (key, def) -> def);
    }

    static List<Row> rows(Sheet sheet, int section, Function<String,String> fallback,
            BiFunction<String,String,String> translate) {
        var rows = new ArrayList<Row>();
        entries.forEach((id, entry) -> {
            if (entry.section != section || !sheet.values().containsKey(id)) return;
            double v = sheet.get(id);
            String text = switch (entry.unit) {
                case VALUE -> Sheet.number(v);
                case RATE -> Sheet.number(100*v)+"%";
                case BONUS -> Sheet.number(100*(v-1))+"%";
                case POINTS -> Sheet.number(100*(v-1));
            };
            String name = translate.apply("coco_combat.stat." + id.replace(':', '.'), entry.name);
            rows.add(new Row(id,name,text));
        });
        if (section == OTHER) sheet.values().keySet().stream()
            .filter(key -> key.contains(":") && !entries.containsKey(key)).sorted()
            .forEach(key -> rows.add(new Row(key,fallback.apply(key),Sheet.number(sheet.get(key)))));
        return List.copyOf(rows);
    }
}
