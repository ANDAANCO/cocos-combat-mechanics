package hexmedea.coco;

import static hexmedea.coco.Mitigation.*;
import java.util.List;

public final class MitigationTest {
    private static void eq(double x,double y) {
        if (!(Math.abs(x-y)<1e-10)) throw new AssertionError(x+" != "+y);
    }
    private static void bad(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("invalid input accepted");
    }
    public static void main(String[] ignored) {
        for (double[] point : new double[][]{{0,1000},{25,2000./3},{50,500},{75,300},
                {100,1500./7},{104,12500./61},{200,100},{250,1500./19}}) {
            var part=new Part(1000,MAGIC,Defense.of(point[0],123,0,0));
            eq(quote(K10,part).damage(),point[1]);
            eq(new Sheet(1,Sheet.Mode.PACK,java.util.Map.of("resist",point[0])).hit(1000,true).damage(),point[1]);
        }
        var high=new Defense(220,0,0,0,20,.75);
        eq(quote(K10,new Part(1000,MAGIC,high)).damage(),500);
        eq(quote(K10,new Part(1000,MAGIC,high,true,false,false)).damage(),1000);
        eq(quote(K10,new Part(1000,new Channel("frost",50,false),Defense.of(200,0,0,0))).damage(),200);
        eq(quote(K10,new Part(1000,PHYSICAL,Defense.of(100,0,40,0))).damage(),2000.0/47);
        eq(quote(K10,new Part(1000,PHYSICAL,Defense.of(100,0,40,43))).damage(),3396000.0/137125);
        eq(quote(K10,new Part(20,PHYSICAL,Defense.of(-20,0,8,0))).damage(),192.0/13);
        eq(quote(K10,new Part(1000,PHYSICAL,Defense.of(100,0,40,60))).effectiveLife(),46);
        var d=Defense.of(0,20,0,0);
        var magic=new Part(80,MAGIC,Defense.of(50,80,0,0));
        var parts=group(K10,List.of(new Part(24,PHYSICAL,d,true,false,false),new Part(56,PHYSICAL,d),magic));
        eq(parts.get(0).damage()+parts.get(1).damage(),57.6);
        eq(parts.get(2).damage(),40);
        eq(quote(K10,new Part(20,PHYSICAL,new Defense(60,0,0,0,20,.5))).damage(),10);
        eq(quote(K10,new Part(20,MAGIC,new Defense(-50,0,0,0,20,1))).damage(),30);
        eq(quote(K10,new Part(20,PHYSICAL,Defense.of(-20,0,40,43),true,true,true)).damage(),20);
        eq(quote(K10,new Part(20,new Channel("test",80,false),Defense.of(80,1000,0,0))).damage(),10);
        var huge=quote(K10,new Part(100,PHYSICAL,Defense.of(1e175,0,1e175,1e175)));
        if (!(huge.damage()>0 && huge.damage()<1e-165)) throw new AssertionError();
        for(double a:new double[]{-100,-20,-.01,0,.1,30,100,1000}) {
            double last=-1;
            for(int raw=0; raw<=2000;raw++) {
                var value=quote(K10,new Part(raw,PHYSICAL,Defense.of(a,200,16,40))).damage();
                if (!(value>last)) throw new AssertionError("non-monotone raw damage");
                last=value;
            }
        }
        bad(()->new Rules(0,8,12,40));
        bad(()->new Part(-1,PHYSICAL,d));
        bad(()->Defense.of(Double.NaN,0,0,0));
        bad(()->new Defense(0,0,0,0,0,1.1));
        bad(()->group(K10,List.of(new Part(20,new Channel("magic",1,false),d),magic)));
        System.out.println("MitigationTest PASS");
    }
}
