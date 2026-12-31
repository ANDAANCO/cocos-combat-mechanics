package hexmedea.coco;

import java.util.Map;

public class SheetTest {
    public static void main(String[] args) {
        var s = new Sheet(7, Sheet.Mode.PACK, Map.of("armor",100d,"protection",40d,
            "resist",25d,"spellProtection",16d,"resistance",5d,"oak",14d));
        assert Math.abs(s.hit(1000,false).damage()-24.7657247) < 1e-6;
        assert s.hit(80,true).equals(Mitigation.quote(Mitigation.K10,
            new Mitigation.Part(80,Mitigation.MAGIC,Mitigation.Defense.of(25,0,16,43))));
        var signed = new Sheet(8,Sheet.Mode.OFF,Map.of("armor",-20d,"toughness",10d));
        assert signed.hit(5,false).damage()>5;
        assert signed.hit(1000,false).damage()<1000;
        assert signed.hit(5,true).damage()==5;
        assert Sheet.number(0.00003).equals("0.00003");
        assert Sheet.number(-100.25).equals("-100.25");
        var near = new Sheet(1, Sheet.Mode.VANILLA, Map.of("armor", 1e12)).hit(100,false);
        assert !Sheet.reduction(near).equals("100%");
        assert !Sheet.number(near.damage()).equals("0");
        try {
            new Sheet(1,Sheet.Mode.LOCAL,Map.of("armor",Double.NaN));
            throw new AssertionError("NaN");
        } catch (IllegalArgumentException expected) {}
        System.out.println("PASS: physical, magic, effects, signed armor, hit size, near immunity, precision");
    }
}
