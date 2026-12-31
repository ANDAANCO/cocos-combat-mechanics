package hexmedea.coco;

import static hexmedea.coco.Mitigation.*;

/** A single reading of stable armor and live resistance. Retains the 0.9 inspection API. */
public record BirthResistance(double armor, double nativeFraction, double points) {
    public BirthResistance {
        if (!Double.isFinite(armor) || armor < 0 || !Double.isFinite(nativeFraction) ||
                nativeFraction < 0 || !Double.isFinite(points))
            throw new IllegalArgumentException("invalid armor or resistance");
    }

    public static BirthResistance convert(double armor, double nativeFraction) {
        double fraction = nativeFraction / (1 + armor / PHYSICAL.scale());
        // Immunity and extreme vulnerability have no finite rating. Keep their exact multiplier.
        return new BirthResistance(armor,nativeFraction,representable(fraction) ? magicPoints(fraction) : 0);
    }

    private static boolean representable(double fraction) { return fraction > 0 && fraction < 2; }

    public double factor(double currentNative) {
        if (!Double.isFinite(currentNative) || currentNative < 0)
            throw new IllegalArgumentException("invalid native resistance");
        double fraction = currentNative / (1 + armor / PHYSICAL.scale());
        if (!representable(fraction)) return fraction;
        double net = currentNative == nativeFraction ? points : magicPoints(fraction);
        return quote(K10,new Part(1,MAGIC,Defense.of(net,0,0,0))).damage();
    }
}
