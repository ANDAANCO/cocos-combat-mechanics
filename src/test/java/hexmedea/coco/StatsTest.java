package hexmedea.coco;
import hexmedea.coco.Stats.Points;

public final class StatsTest {
    public static void main(String[] args) {
        for (double[] v:new double[][]{{-8,0},{0,0},{.2,.5},{10,25},{19.8,49.5},{20,50},{30,50},{10000,50}})
            assert near(Stats.armorResistance(v[0]),v[1]);
        assert near(Stats.armorResistance(30)+30+100*Stats.RESIST,110);
        var zero=Points.ZERO.bonuses();
        assert zero.equals(new Stats.Bonuses(0,0,0,0,0,0,0,0,0));
        for (double bad:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY}) {
            try {new Points(0,bad,0); throw new AssertionError();} catch (IllegalArgumentException ok) {}
        }
        var rng=new java.util.Random(123102);
        for (int i=0;i<100000;i++) {
            int s=rng.nextInt(10000),a=rng.nextInt(10000),n=rng.nextInt(10000);
            var b=new Points(s,a,n).bonuses();
            assert b.health()==s && near(b.regen(),s/100.) && near(b.attack(),s/100.);
            assert near(b.armor(),a/5.) && near(b.attackSpeed(),a/100.) && near(b.movement(),a*3/100000.);
            assert b.mana()==n*6 && near(b.resistance(),n*3/10.) && near(b.spellPower(),n/1000.);
        }
        System.out.println("StatsTest PASS 100000 vectors");
    }
    private static boolean near(double a,double b) {return Math.abs(a-b)<1e-10;}
}
