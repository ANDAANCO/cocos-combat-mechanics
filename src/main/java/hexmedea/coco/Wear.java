package hexmedea.coco;

/** Per-item nominal loss before item hooks and Unbreaking. A receipt never enters this API. */
public final class Wear {
    private Wear() {}
    public static final double DEFAULT_RATE = 0.25;
    public record Debit(int points, double carry) {}

    public static final int CHANCES=3;
    public record Guard(int charged, int used, boolean warn) {}

    /** Called only after the host has rolled its durability enchantment. */
    public static Guard guard(int remaining, int loss, int used) {
        if (remaining<1 || loss<0 || used<0 || used>CHANCES) throw new IllegalArgumentException("guard input");
        if (loss==0) return new Guard(0,used,false);
        if (loss>=remaining && used<CHANCES) return new Guard(remaining-1,used+1,true);
        return new Guard(loss,used,remaining-loss==1);
    }

    public static Debit quote(double exposed, double carry, double rate) {
        if (!(exposed>=0) || !Double.isFinite(exposed) || !(rate>=0) || !Double.isFinite(rate)
                || !(carry>=0 && carry<1)) throw new IllegalArgumentException("wear input");
        if (exposed==0 || rate==0) return new Debit(0,carry);
        double cost=exposed*rate + carry;
        // ItemStack accepts an int. Avoid wraparound for hits beyond its representable range.
        if (cost>=Integer.MAX_VALUE) return new Debit(Integer.MAX_VALUE,0);
        // Merge roundoff at an integer boundary (e.g. ten increments of 0.1).
        double nearest=Math.rint(cost);
        if (nearest>0 && Math.abs(cost-nearest)<=4*Math.ulp(cost)) cost=nearest;
        int whole=(int)cost;
        return new Debit(whole,cost-whole);
    }
}
