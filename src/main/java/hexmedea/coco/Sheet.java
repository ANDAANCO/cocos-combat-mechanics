package hexmedea.coco;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Map;

import static hexmedea.coco.Mitigation.*;

/** Read-only inventory snapshot. Attribute IDs are namespaced, calculated fields are not. */
public record Sheet(int entity, Mode mode, Map<String, Double> values) {
    public enum Mode { LOCAL, OFF, SHADOW, VANILLA, PACK }

    public Sheet {
        values = Map.copyOf(values);
        if (mode == null || values.values().stream().anyMatch(n -> !Double.isFinite(n)))
            throw new IllegalArgumentException("Invalid combat sheet");
    }

    public double get(String key) {
        return values.getOrDefault(key, 0d);
    }

    /** One neutral, single-channel hit. No penetration, conditional blocks, shields or payments. */
    public Result hit(double raw, boolean magic) {
        var defense = Defense.of(get(magic ? "resist" : "armor"), magic ? 0 : get("toughness"),
            get(magic ? "spellProtection" : "protection"), 3 * get("resistance") + 2 * get("oak"));
        return quote(K10, new Part(raw, magic ? MAGIC : PHYSICAL, defense));
    }

    public static String number(double n) {
        if (!Double.isFinite(n)) return "—";
        if (n == 0) return "0";
        var value = BigDecimal.valueOf(n);
        if (Math.abs(n) < .001 || Math.abs(n) >= 1e7)
            return value.round(new MathContext(3, RoundingMode.HALF_UP)).stripTrailingZeros().toString();
        return value.setScale(Math.abs(n)<1 ? 5:3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** Always keep a nonzero remainder visible, even near immunity. */
    public static String reduction(Result result) {
        return reduction(result, "余 ");
    }

    public static String reduction(Result result, String remainderPrefix) {
        double fraction = 1 / result.effectiveLife();
        if (fraction < .00001) return remainderPrefix + number(100 * fraction) + "%";
        return number(100 * (1 - fraction)) + "%";
    }
}
