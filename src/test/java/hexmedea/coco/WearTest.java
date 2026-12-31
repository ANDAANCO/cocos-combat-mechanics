package hexmedea.coco;

public final class WearTest {
    public static void main(String[] args) {
        for(int remaining : new int[]{1,2,500,100000}) {
            for(int used=0;used<=3;used++) {
                assert Wear.guard(remaining,0,used).equals(new Wear.Guard(0,used,false));
                if(remaining>1) assert Wear.guard(remaining,remaining-1,used).equals(new Wear.Guard(remaining-1,used,true));
                for(int loss:new int[]{remaining,remaining+1,Integer.MAX_VALUE}) {
                    var guard=Wear.guard(remaining,loss,used);
                    assert guard.used()==Math.min(3,used+1);
                    assert guard.charged()==(used==3 ? loss : remaining-1);
                    assert guard.warn()==(used<3);
                }
            }
        }
        var hit=Wear.quote(1000/23.5,0,Wear.DEFAULT_RATE);
        assert hit.points()==10 && Math.abs(hit.carry()-30./47)<1e-12;
        assert Wear.quote(0,.75,.25).equals(new Wear.Debit(0,.75));
        assert Wear.quote(3,.25,.25).equals(new Wear.Debit(1,0));
        assert Wear.quote(100,.75,0).equals(new Wear.Debit(0,.75));
        var tiny=new Wear.Debit(0,0);
        for (int i=0;i<10;i++) tiny=Wear.quote(.4,tiny.carry(),.25);
        assert tiny.equals(new Wear.Debit(1,0));
        assert Wear.quote(8,.5,.125).equals(new Wear.Debit(1,.5));
        assert Wear.quote(Double.MAX_VALUE,0,1).points()==Integer.MAX_VALUE;
        for (double bad:new double[]{-1,Double.NaN,Double.POSITIVE_INFINITY}) {
            try {Wear.quote(bad,0,.25); throw new AssertionError();} catch(IllegalArgumentException ok){}
        }
        var random=new java.util.Random(1231);
        long units=0,used=0;
        double tail=0;
        for (int i=0;i<100000;i++) {
            int n=random.nextInt(100000);
            units+=n;
            var x=Wear.quote(n/256.,tail,.25);
            used+=x.points();
            tail=x.carry();
            assert used==units/1024 && tail==(units%1024)/1024.;
        }
        System.out.println("WearTest PASS 100000 hits");
    }
}
