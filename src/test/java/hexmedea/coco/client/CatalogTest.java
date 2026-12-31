package hexmedea.coco.client;

import hexmedea.coco.Sheet;
import java.util.Map;

public class CatalogTest {
    public static void main(String[] args) {
        var sheet=new Sheet(1,Sheet.Mode.PACK,Map.of(
            "irons_spellbooks:spell_resist",1.25, "irons_spellbooks:spell_power",1.5,
            "irons_spellbooks:fire_magic_resist",.95, "aghanim_l2:cooldown_reduction",.17,
            "minecraft:generic.movement_speed",.10003, "other:unlisted",3d, "armor",100d));
        assert Guide.TOPICS.length==8;
        var names=new java.util.HashSet<String>();
        for (int index=0;index<Guide.TOPICS.length;index++) {
            var topic=Guide.TOPICS[index];
            assert names.add(topic.label()) && topic.icon()>0 && topic.icon()<16;
            var page=Guide.page(index,sheet);
            assert page.length==4 && (index==0 || !page[0].equals(Guide.page(0,sheet)[0]));
        }
        assert Guide.TOPICS[7].label().equals("三属性") && Guide.page(7,sheet)[0].contains("智力");
        var points=new Sheet(1,Sheet.Mode.PACK,Map.of("coco_combat:strength",20d,
            "coco_combat:agility",30d,"coco_combat:intelligence",15d));
        var axes=Catalog.rows(points,Catalog.COMBAT,key->{throw new AssertionError(key);});
        assert axes.stream().map(Catalog.Row::text).toList().equals(java.util.List.of("20","30","15"));
        var spell=Catalog.rows(sheet,Catalog.SPELL,key -> key);
        assert spell.size()==2;
        assert spell.get(0).text().equals("150%");
        assert spell.get(1).text().equals("25");
        assert Catalog.rows(sheet,Catalog.SCHOOL,key->key).get(0).text().equals("-5");
        assert Catalog.rows(sheet,Catalog.ACCESSORY,key->key).get(0).text().equals("17%");
        var other=Catalog.rows(sheet,Catalog.OTHER,key->"扩展");
        assert other.size()==2 && other.get(1).name().equals("扩展");
        assert other.get(0).text().equals("0.10003");
        System.out.println("PASS: 8 guide topics, 3 axes, stat units, movement precision, uncatalogued provider");
    }
}
