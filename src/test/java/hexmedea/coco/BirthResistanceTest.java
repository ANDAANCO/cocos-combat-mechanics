package hexmedea.coco;

import static hexmedea.coco.Mitigation.*;

public final class BirthResistanceTest {
    private static void close(double result, double expected) {
        if (!(Math.abs(result-expected)<1e-9)) throw new AssertionError(result+" vs "+expected);
    }
    public static void main(String[] args) {
        close(BirthResistance.convert(0,1).points(),0);
        close(BirthResistance.convert(10,1).points(),25);
        close(BirthResistance.convert(20,1).points(),50);
        close(BirthResistance.convert(40,1).points(),68.75);
        close(BirthResistance.convert(0,.75).points(),50d/3);
        close(BirthResistance.convert(20,.75).points(),62.5);
        close(BirthResistance.convert(0,1.5).points(),-50);
        int count=0;
        for (double armor : new double[]{0,.5,2,5,10,15,19.999,20,20.5,30,40,50,100,1024}) {
            var physical=quote(K10,new Part(1,PHYSICAL,Defense.of(armor,0,0,0)));
            var normal=BirthResistance.convert(armor,1);
            close(normal.factor(1),physical.damage());
            for (int i=0;i<=4000;i++) {
                double f=i/1000d, expected=f*20/(20+armor);
                var snapshot=BirthResistance.convert(armor,f);
                close(snapshot.factor(f),expected);
                close(normal.factor(f),expected);
                if (expected>0 && expected<2)
                    close(quote(K10,new Part(1,MAGIC,Defense.of(snapshot.points(),0,0,0))).damage(),expected);
                count++;
            }
        }
        for (double x : new double[]{-1,0,2,Double.POSITIVE_INFINITY,Double.NaN}) {
            try { magicPoints(x); throw new AssertionError(x); }
            catch (IllegalArgumentException expected) { }
        }
        System.out.println(count+" mob fractions, physical equivalence and signed inverse OK");
    }
}
