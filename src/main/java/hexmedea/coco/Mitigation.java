package hexmedea.coco;

import java.util.List;
import java.util.Objects;

/** Stateless rating model. Input points are net of debuffs, before penetration. */
public final class Mitigation {
    private Mitigation() {}
    public record Rules(double synergy, double protectionScale, double effectScale, double toughnessScale) {
        public Rules {
            if (!Double.isFinite(synergy) || synergy < 1) throw new IllegalArgumentException("K must be >= 1");
            positive(protectionScale); positive(effectScale); positive(toughnessScale);
        }
    }
    public static final Rules K10 = new Rules(10, 8, 12, 40);

    public record Channel(String id, double scale, boolean usesToughness) {
        public Channel {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("channel");
            positive(scale);
        }
    }
    public static final Channel PHYSICAL = new Channel("physical", 20, true);
    public static final Channel MAGIC = new Channel("magic", 50, false);
    private static final double MAGIC_BREAK = 50, MAGIC_EXTRA_SCALE = 30;

    /** Inverse of the magic layer alone. Its signed damage fraction lies strictly between 0 and 2. */
    public static double magicPoints(double fraction) {
        if (!(fraction > 0 && fraction < 2)) throw new IllegalArgumentException("magic fraction");
        if (fraction > 1) return finite(MAGIC.scale * (1-fraction) / (2-fraction));
        double rating = 1/fraction - 1;
        double threshold = MAGIC_BREAK / MAGIC.scale;
        return finite(rating <= threshold ? rating * MAGIC.scale :
            MAGIC_BREAK + (rating-threshold) / (1/MAGIC.scale + 1/MAGIC_EXTRA_SCALE));
    }

    public record Defense(double net, double toughness, double protection, double effect,
                          double flatPen, double penetration) {
        public Defense {
            finite(net);
            nonnegative(toughness); nonnegative(protection); nonnegative(effect);
            nonnegative(flatPen); nonnegative(penetration);
            if (penetration > 1) throw new IllegalArgumentException("penetration > 1");
        }
        public static Defense of(double net, double toughness, double protection, double effect) {
            return new Defense(net, toughness, protection, effect, 0, 0);
        }
    }
    /** Bypassing a specialization also bypasses any vulnerability and toughness in that layer. */
    public record Part(double raw, Channel channel, Defense defense, boolean bypassSpecial,
                       boolean bypassProtection, boolean bypassEffect) {
        public Part {
            nonnegative(raw);
            Objects.requireNonNull(channel);
            Objects.requireNonNull(defense);
        }
        public Part(double raw, Channel channel, Defense defense) {
            this(raw, channel, defense, false, false, false);
        }
    }
    public record Result(double afterPen, double toughness, double a, double b, double c,
                         double synergy, double effectiveLife, double damage) {}

    public static Result quote(Rules rules, Part p) {
        return quote(rules, p, p.raw);
    }

    /** Each call represents one real hit. Technical segments share only their own channel's raw amount. */
    public static List<Result> group(Rules rules, List<Part> parts) {
        var batch = List.copyOf(parts);
        var channels = new java.util.HashMap<String,Channel>();
        var totals = new java.util.HashMap<Channel,Double>();
        for (Part p : batch) {
            Channel ch = p.channel;
            if (!channels.computeIfAbsent(ch.id, key -> ch).equals(ch))
                throw new IllegalArgumentException("conflicting channel definitions");
        }
        batch.stream().sorted(java.util.Comparator.comparingDouble(Part::raw))
            .forEach(p -> totals.merge(p.channel, p.raw, Double::sum));
        return batch.stream().map(p -> quote(rules,p,totals.get(p.channel))).toList();
    }

    private static Result quote(Rules rules, Part part, double total) {
        nonnegative(total);
        Defense d = part.defense;
        double base = part.bypassSpecial ? 0 : d.net;
        double net = base <= 0 ? base : Math.max(0, base - d.flatPen) * (1 - d.penetration);
        double h = rules.toughnessScale;
        double fraction = total > h ? 1 / (1 + h / total) : (total / h) / (1 + total / h);
        double tough = !part.bypassSpecial && part.channel.usesToughness ? d.toughness * fraction : 0;
        double scale = part.channel.scale;
        // Invert the signed single-layer multiplier. Negative A stays >= -1/2.
        double rating = net >= 0 ? net / scale : -1 / (2 + scale / -net);
        // Only the portion of net spell resistance above 50 earns the additional rating.
        if (MAGIC.equals(part.channel) && net > MAGIC_BREAK) rating += (net - MAGIC_BREAK) / MAGIC_EXTRA_SCALE;
        double a = rating + tough / scale;
        double b = part.bypassProtection ? 0 : d.protection / rules.protectionScale;
        double c = part.bypassEffect ? 0 : d.effect / rules.effectScale;
        double sum = finite(a + b + c);
        double k = rules.synergy;
        // Normalize first. A*B can overflow while the quotient remains representable.
        double m = Math.max(k,Math.max(a,Math.max(b,c)));
        double cross = k * (((a/m)*b + (b/m)*c + (c/m)*a) / (k/m + sum/m));
        double life = positive(1 + sum + cross);
        double damage = finite(part.raw / life);
        if (part.raw > 0 && damage == 0) throw new ArithmeticException("damage underflow");
        return new Result(net,tough,a,b,c,cross,life,damage);
    }

    private static double positive(double value) {
        if (finite(value) <= 0) throw new IllegalArgumentException("positive number required");
        return value;
    }
    private static void nonnegative(double value) {
        if (finite(value) < 0) throw new IllegalArgumentException("negative input");
    }
    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("non-finite amount");
        return value;
    }
}
