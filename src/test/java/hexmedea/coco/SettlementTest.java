package hexmedea.coco;

import java.util.*;
import static hexmedea.coco.Settlement.*;

/** Plain Java entry point. Tests also run with assertions disabled. */
public final class SettlementTest {
    private static final Rules SHARED = new Rules(10, false, Map.of());
    private static final Rules SPLIT = new Rules(10, true, Map.of());
    private static final Segment P = new Segment("P", 20, true, true);
    private static final Segment M = new Segment("M", 30, true, true);
    private static void check(boolean pass) {
        if (!pass) throw new AssertionError();
    }
    private static void eq(double actual, double wanted) {
        if (!(Math.abs(actual - wanted) < 1e-10)) throw new AssertionError(actual + " != " + wanted);
    }
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException ok) { return; }
        throw new AssertionError("expected rejection");
    }
    private static Hit hit(long id, long tick, Segment... parts) {
        return new Hit(id, tick, false, false, List.of(parts));
    }
    private static void conserved(Plan plan) {
        double paid = plan.wardPaid().values().stream().mapToDouble(d -> d).sum();
        eq(plan.delta(), paid + plan.absorbed() + plan.commonPaid() + plan.due());
        eq(plan.due(), plan.lost() + plan.overkill());
        eq(plan.before().health() - plan.after().health(), plan.lost());
    }

    public static void main(String[] args) {
        Snapshot s = Snapshot.start("t", 1, 80, List.of(new Ward("w", "P", 20, 0, 40)), 20, 0);
        Plan a = quote(s, hit(1, 0, P, M), SPLIT);
        check(a.equals(quote(s, hit(1, 0, M, P), SPLIT)));
        check(a.equals(quote(s, hit(1, 0, M, new Segment("P", 8, true, true),
                new Segment("P", 12, true, true)), SPLIT)));
        eq(a.due(), 10);
        eq(a.wardPaid().get("w"), 20);
        eq(a.absorbed(), 20);
        conserved(a);
        Snapshot next = commit(s, a);
        check(commit(next, a) == next);
        check(quote(next, hit(1, 0, P), SPLIT).status() == Status.DUPLICATE);
        reject(() -> commit(next, quote(s, hit(2, 1, P), SPLIT)));
        reject(() -> commit(Snapshot.start("u", 1, 80, List.of(), 0, 0), a));
        reject(() -> commit(Snapshot.start("t", 2, 80, List.of(), 0, 0), a));
        eq(quote(next, hit(2, 1, M, P), SPLIT).delta(), 0);
        eq(quote(next, hit(2, 1, M), SPLIT).delta(), 30);
        eq(quote(next, hit(2, 10, P, M), SPLIT).delta(), 50);

        Plan covered = quote(s, hit(1, 0, P), SHARED);
        eq(covered.lost(), 0);
        eq(covered.after().wards().get(0).balance(), 0);
        eq(covered.after().absorption(), 20);
        Snapshot bare = Snapshot.start("t", 1, 100, List.of(), 0, 0);
        Snapshot first = quote(bare, hit(1, 0, new Segment("P", 4, true, true)), SHARED).after();
        check(quote(first, new Hit(2, 1, true, false, List.of(M)), SHARED).after() == first);
        Plan bypass = quote(first, new Hit(3, 2, false, true, List.of(M)), SHARED);
        eq(bypass.delta(), 30);
        check(first.windows().equals(bypass.after().windows()));
        Plan larger = quote(bypass.after(), hit(4, 9, new Segment("M", 40, true, true)), SHARED);
        eq(larger.delta(), 36);
        eq(quote(larger.after(), hit(5, 10, P), SHARED).delta(), 20);
        eq(quote(larger.after(), hit(5, 9, P), SHARED).delta(), 0);
        conserved(larger);

        Snapshot capped = Snapshot.start("x", 0, 5, List.of(
                new Ward("z", "P", 10, 1, 12), new Ward("a", "P", 4, 1, 12),
                new Ward("expired", "P", 20, 0, 1)), 8, 4);
        Plan last = quote(capped, hit(1, 1, P, M), new Rules(10, true, Map.of("P", .5)));
        check(last.wardPaid().equals(Map.of("a", 4.0, "z", 6.0)));
        eq(last.absorbed(), 8);
        eq(last.commonPaid(), 4);
        eq(last.unpaid().get(0).amount(), 21);
        eq(last.unpaid().get(1).amount(), 7);
        eq(last.due(), 28);
        eq(last.lost(), 5);
        eq(last.overkill(), 23);
        check(last.lethal());
        conserved(last);
        check(quote(last.after(), hit(2, 2, M), SHARED).status() == Status.DEAD);
        Plan direct = quote(s, hit(1, 0, new Segment("P", 30, false, false)), SPLIT);
        eq(direct.lost(), 30);
        eq(direct.after().absorption(), 20);
        eq(direct.after().wards().get(0).balance(), 20);
        reject(() -> new Segment("P", Double.NaN, true, true));
        reject(() -> new Rules(10, true, Map.of("P", 1.01)));
        System.out.println("SettlementTest PASS");
    }
}
