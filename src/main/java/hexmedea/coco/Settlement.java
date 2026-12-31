package hexmedea.coco;

import java.util.*;

/**
 * Plans one accepted attack group, after mitigation. No world access or mutation.
 * The host serializes commits per target/life and assigns increasing sequence IDs.
 */
public final class Settlement {
    private Settlement() {}

    public record Access(String channel, boolean specific, boolean shared) implements Comparable<Access> {
        public Access { key(channel); }
        @Override public int compareTo(Access other) {
            int c = channel.compareTo(other.channel);
            if (c == 0) c = Boolean.compare(specific, other.specific);
            return c != 0 ? c : Boolean.compare(shared, other.shared);
        }
    }
    public record Segment(Access access, double amount) {
        public Segment { Objects.requireNonNull(access); valid(amount); }
        public Segment(String channel, double amount, boolean specific, boolean shared) {
            this(new Access(channel, specific, shared), amount);
        }
    }
    /** Empty per-channel limits imply full payment. Window width is in host ticks. */
    public record Rules(long width, boolean splitByAccess, Map<String, Double> limits) {
        public Rules {
            if (width <= 0) throw new IllegalArgumentException("window width");
            limits = Map.copyOf(limits);
            limits.forEach((channel, rate) -> {
                key(channel);
                if (valid(rate) > 1) throw new IllegalArgumentException("ward fraction");
            });
        }
    }
    public record Hit(long sequence, long tick, boolean canceled, boolean bypass, List<Segment> parts) {
        public Hit {
            if (sequence < 1 || tick < 0) throw new IllegalArgumentException("hit sequence or tick");
            parts = List.copyOf(parts);
        }
    }
    /** Per-channel wards expire at the exclusive tick. Lower priority numbers pay first. */
    public record Ward(String id, String channel, double balance, int priority, long until) {
        public Ward { key(id); key(channel); valid(balance); }
    }
    public record Peak(long until, double amount) {
        public Peak { valid(amount); }
    }
    public record Snapshot(String target, long life, long revision, long lastSequence, long tick,
                           double health, List<Ward> wards, double absorption, double common,
                           Map<List<Access>, Peak> windows) {
        public Snapshot {
            key(target);
            if (life < 0 || revision < 0 || lastSequence < 0 || tick < 0)
                throw new IllegalArgumentException("snapshot version");
            valid(health); valid(absorption); valid(common);
            wards = wards.stream().sorted(Comparator.comparingInt(Ward::priority)
                    .thenComparingLong(Ward::until).thenComparing(Ward::id)).toList();
            Set<String> ids = new HashSet<>();
            for (Ward w : wards)
                if (!ids.add(w.id)) throw new IllegalArgumentException("duplicate ward");
            Map<List<Access>, Peak> copy = new HashMap<>();
            windows.forEach((k, v) -> copy.put(List.copyOf(k), v));
            windows = Map.copyOf(copy);
        }
        public static Snapshot start(String target, long life, double health, List<Ward> wards,
                                     double absorption, double common) {
            return new Snapshot(target, life, 0, 0, 0, health, wards, absorption, common, Map.of());
        }
    }

    public enum Status { ACCEPTED, CANCELED, DUPLICATE, DEAD, BLOCKED }
    public record Plan(Status status, Snapshot before, Snapshot after, double full, double delta,
                       Map<String, Double> wardPaid, double absorbed, double commonPaid,
                       List<Segment> unpaid, double due, double lost, double overkill) {
        public Plan { wardPaid = Map.copyOf(wardPaid); unpaid = List.copyOf(unpaid); }
        public boolean lethal() { return before.health > 0 && after.health == 0; }
    }

    private static Plan skip(Status reason, Snapshot s, double full) {
        return new Plan(reason, s, s, full, 0, Map.of(), 0, 0, List.of(), 0, 0, 0);
    }

    public static Plan quote(Snapshot s, Hit hit, Rules rules) {
        if (hit.canceled) return skip(Status.CANCELED, s, 0);
        if (hit.sequence <= s.lastSequence) return skip(Status.DUPLICATE, s, 0);
        if (hit.tick < s.tick) throw new IllegalArgumentException("time reversal");
        if (s.health == 0) return skip(Status.DEAD, s, 0);

        // Sort even equal-access amounts, so reordering segments cannot change a floating-point sum.
        TreeMap<Access, Double> due = new TreeMap<>();
        hit.parts.stream().filter(p -> p.amount > 0).sorted(Comparator.comparingDouble(Segment::amount))
                .forEach(p -> due.merge(p.access, p.amount, Double::sum));
        double full = valid(due.values().stream().mapToDouble(d -> d).sum());
        if (full == 0) return skip(Status.BLOCKED, s, 0);
        List<Access> group = rules.splitByAccess ? List.copyOf(due.keySet()) : List.of();
        Map<List<Access>, Peak> windows = new HashMap<>(s.windows);
        double delta = full;
        if (!hit.bypass) {
            windows.values().removeIf(p -> p.until <= hit.tick);
            Peak peak = windows.get(group);
            if (peak != null) {
                delta -= peak.amount;
                if (delta <= 0) return skip(Status.BLOCKED, s, full);
                double scale = delta / full;
                due.replaceAll((k, d) -> d * scale);
            }
            long until = peak == null ? Math.addExact(hit.tick, rules.width) : peak.until;
            windows.put(group, new Peak(until, full));
        }

        // Freeze each cap before spending. All sources of the same channel share that cap.
        Map<String, Double> caps = new HashMap<>();
        due.forEach((k, d) -> { if (k.specific) caps.merge(k.channel, d, Double::sum); });
        caps.replaceAll((k, d) -> d * rules.limits.getOrDefault(k, 1.0));
        List<Ward> nextWards = new ArrayList<>();
        Map<String, Double> paid = new LinkedHashMap<>();
        for (Ward w : s.wards) {
            double cap = caps.getOrDefault(w.channel, 0.0);
            double spent = w.until <= hit.tick || cap == 0 ? 0
                    : spend(due, w.channel, Math.min(w.balance, cap));
            if (spent > 0) {
                paid.put(w.id, spent);
                caps.put(w.channel, cap - spent);
                nextWards.add(new Ward(w.id, w.channel, w.balance - spent, w.priority, w.until));
            } else nextWards.add(w);
        }
        double absorbed = spend(due, null, s.absorption);
        double common = spend(due, null, s.common);
        double amount = valid(due.values().stream().mapToDouble(d -> d).sum());
        double lost = Math.min(amount, s.health);
        Snapshot after = new Snapshot(s.target, s.life, Math.incrementExact(s.revision), hit.sequence,
                hit.tick, s.health - lost, nextWards, s.absorption - absorbed, s.common - common, windows);
        List<Segment> unpaid = due.entrySet().stream()
                .map(e -> new Segment(e.getKey(), e.getValue())).toList();
        return new Plan(Status.ACCEPTED, s, after, full, delta, paid, absorbed, common,
                unpaid, amount, lost, amount - lost);
    }

    /** A null channel is a shared pool. Proportionally distribute, assigning residue in stable order. */
    private static double spend(TreeMap<Access, Double> due, String channel, double available) {
        if (available == 0) return 0;
        List<Access> keys = due.keySet().stream().filter(k -> due.get(k) > 0 &&
                (channel == null ? k.shared : k.specific && channel.equals(k.channel))).toList();
        double total = keys.stream().mapToDouble(due::get).sum();
        if (available >= total) {
            for (Access k : keys) due.put(k, 0.0);
            return total;
        }
        double left = available;
        for (int i = 0; i < keys.size() && left > 0; i++) {
            Access k = keys.get(i);
            double d = due.get(k);
            double part = i == keys.size() - 1 ? left : available * (d / total);
            double used = Math.min(d, Math.min(part, left));
            due.put(k, d - used);
            left -= used;
        }
        return available - left;
    }

    /** Call within the host's target lock. On conflict, re-quote against its new snapshot. */
    public static Snapshot commit(Snapshot current, Plan plan) {
        Snapshot base = plan.before;
        if (!current.target.equals(base.target) || current.life != base.life)
            throw new IllegalArgumentException("wrong target or life");
        if (plan.status != Status.ACCEPTED || plan.after.lastSequence <= current.lastSequence)
            return current;
        if (current.revision != base.revision || !current.equals(base))
            throw new IllegalStateException("stale plan");
        return plan.after;
    }

    private static void key(String s) {
        if (s == null || s.isBlank()) throw new IllegalArgumentException("missing key");
    }
    private static double valid(double n) {
        if (!Double.isFinite(n) || n < 0) throw new IllegalArgumentException("invalid amount");
        return n;
    }
}
