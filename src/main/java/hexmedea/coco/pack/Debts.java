package hexmedea.coco.pack;

import hexmedea.aghanim.combat.DamageDebt;
import hexmedea.aghanim.combat.Dlc1Combat;
import hexmedea.aghanim.mixin.ProcHurtWindow;
import hexmedea.coco.forge.Compatibility;
import hexmedea.coco.forge.PlayerDefense;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.damage.ISSDamageTypes;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;

/** One ledger owns each outstanding amount. The host still performs its attack, death and totem checks. */
public final class Debts {
    private Debts() {}
    static final String RETRIES = "coco_combat_due_v1";
    static final String ROUNDING = "coco_combat_due_rounding_v1";
    private static final ThreadLocal<Due> CURRENT = new ThreadLocal<>();

    public static boolean active() { return PlayerDefense.mode == PlayerDefense.Mode.PACK; }

    /** Called after cancellation and shields. Let the host pendulum process only unclaimed health loss. */
    public static float defer(Player player, DamageSource source, float net) {
        if (!active() || !(player instanceof ServerPlayer p) || !(net > 0) || !Float.isFinite(net)) return net;
        // This API computes before - max(0, after). Pass the full liability, never an HP-clipped delta.
        if (Dlc1Combat.suspendFalsePromiseDamage(p,source,net,0) == net) return 0;
        if (p.m_21023_(MobEffectRegistry.HEARTSTOP.get())) {
            MagicData.getPlayerMagicData(p).getSyncedData().addHeartstopDamage(net * .5f);
            LedgerStore.changed(p);
            return 0;
        }
        if (Compatibility.strain() && Strain.defer(p,source,net)) {
            LedgerStore.changed(p);
            return 0;
        }
        return net;
    }

    public enum Ledger {
        HEART(ISSDamageTypes.HEARTSTOP), PROMISE(Dlc1Combat.FALSE_PROMISE_DAMAGE),
        STRAIN(Compatibility.strain() ? Strain.TYPE : null), PENDULUM(DamageDebt.TYPE);
        final ResourceKey<DamageType> key;
        Ledger(ResourceKey<DamageType> key) { this.key = key; }
    }
    private static final class Due {
        final ServerPlayer player;
        final DamageSource source;
        final float amount;
        boolean used;
        Due(ServerPlayer p, DamageSource s, float value) { player=p; source=s; amount=value; }
    }

    /** Only the four actual withdrawal sites call this. No tag or ID by itself authorizes a payment. */
    public static boolean collect(ServerPlayer p, DamageSource s, float amount, Ledger owner) {
        if (!active() || owner.key == null || !s.m_276093_(owner.key)) return p.m_6469_(s,amount);
        if (!(amount > 0) || !Float.isFinite(amount) || !p.m_6084_()) return false;
        try (var tx=LedgerStore.scope(p)) { return withdraw(p,s,amount,owner,false); }
    }
    private static boolean withdraw(ServerPlayer p,DamageSource s,float amount,Ledger owner,boolean retry) {
        Due parent = CURRENT.get();
        Due due = new Due(p,s,amount);
        int ticks = p.f_19802_;
        ProcHurtWindow window = (ProcHurtWindow)p;
        float peak = window.aghanim$lastHurt();
        CURRENT.set(due);
        try {
            p.f_19802_ = 0;
            window.aghanim$lastHurt(0);
            p.m_6469_(s,amount);
            return due.used;
        } finally {
            if (parent == null) CURRENT.remove(); else CURRENT.set(parent);
            p.f_19802_ = ticks;
            window.aghanim$lastHurt(peak);
            // Pendulum.tick already retries failed collections. Never create a second claim on it.
            if (!due.used && owner != Ledger.PENDULUM && p.m_6084_()) {
                var data = p.getPersistentData();
                var retries = data.m_128469_(RETRIES);
                retries.m_128347_(owner.name(),retries.m_128459_(owner.name()) + amount);
                data.m_128365_(RETRIES,retries);
                if (!retry) LedgerStore.changed(p);
            }
            if (due.used) LedgerStore.paid(p,owner);
        }
    }

    /** Intercept exactly the synchronous Player.actuallyHurt belonging to this withdrawal. */
    public static boolean payIfDue(Player p, DamageSource s) {
        Due due = CURRENT.get();
        if (due == null || p != due.player || s != due.source) return false;
        if (due.used) return true;
        due.used = true;
        var data = p.getPersistentData();
        double liability = due.amount + data.m_128459_(ROUNDING);
        float before = p.m_21223_();
        float after = (float)Math.max(0, before - Math.max(0,liability));
        if (before > after) {
            p.m_21231_().m_289194_(s,due.amount);
            p.m_21153_(after);
        }
        // Round only the HP write. Carry a signed sub-ULP balance between settlements in this life.
        double residual = after == 0 ? 0 : liability - ((double)before - after);
        if (residual == 0) data.m_128473_(ROUNDING);
        else data.m_128347_(ROUNDING,residual);
        return true;
    }

    public static void retry(ServerPlayer p) {
        if (!active() || !p.m_6084_() || p.m_7500_() || p.m_5833_()) return;
        var data = p.getPersistentData();
        if (!data.m_128441_(RETRIES)) return;
        var retries = data.m_128469_(RETRIES);
        try (var tx=LedgerStore.scope(p)) {
        for (Ledger owner : Ledger.values()) {
            if (!p.m_6084_()) break;
            if (!retries.m_128441_(owner.name())) continue;
            double owed = retries.m_128459_(owner.name());
            if (!(owed > 0) || !Double.isFinite(owed)) {
                retries.m_128473_(owner.name());
                continue;
            }
            // Keep valid balances for unavailable ledgers. Pendulum handles its own retries.
            if (owner.key == null || owner == Ledger.PENDULUM) continue;
            float amount = (float)Math.min(owed,Float.MAX_VALUE);
            var s = DamageSources.get(p.m_9236_(),owner.key);
            retries.m_128473_(owner.name());
            withdraw(p,s,amount,owner,true);
        }
        if (retries.m_128456_()) data.m_128473_(RETRIES);
        }
    }
}
