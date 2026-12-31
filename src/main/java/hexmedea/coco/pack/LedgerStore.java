package hexmedea.coco.pack;

import hexmedea.coco.forge.Compatibility;
import hexmedea.coco.mixin.LifeIoMixin;
import hexmedea.coco.mixin.LifePromiseMixin;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import static java.nio.file.StandardCopyOption.*;

/** The committed player file is the receipt. All changes occur on the owning server thread. */
public final class LedgerStore {
    private LedgerStore() {}
    static final String KEY="coco_combat_ledger_v1", PEND="aghanim_pendulum_debt";
    private static final String PROMISE="promise";
    private static final Map<ServerPlayer,State> states=new WeakHashMap<>();
    private static final class State { int depth; boolean dirty,writing; }

    public static void register() {
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,LedgerStore::login);
        bus.addListener(EventPriority.LOWEST,LedgerStore::clonePlayer);
        bus.addListener(EventPriority.LOWEST,LedgerStore::respawn);
        bus.addListener(EventPriority.LOWEST,LedgerStore::travel);
    }

    public static boolean tracked(Player p) {
        return Debts.active() && p instanceof ServerPlayer && p.getPersistentData().m_128441_(KEY);
    }
    private static CompoundTag book(ServerPlayer p) {
        var data=p.getPersistentData();
        var tag=data.m_128469_(KEY);
        if (!data.m_128441_(KEY)) data.m_128365_(KEY,tag);
        return tag;
    }

    private static void increment(CompoundTag tag,String key) {
        tag.m_128356_(key,tag.m_128454_(key)+1);
    }

    public static final class Scope implements AutoCloseable {
        final ServerPlayer player;
        final State state;
        Scope(ServerPlayer p) {
            player=p;
            state=states.computeIfAbsent(p,k->new State());
            ++state.depth;
        }
        @Override public void close() {
            if (--state.depth==0) flush(player);
        }
    }
    public static Scope scope(Player p) {
        return Debts.active() && p instanceof ServerPlayer sp ? new Scope(sp) : null;
    }

    public static void changed(ServerPlayer p) {
        if (!Debts.active()) return;
        var tag=book(p);
        increment(tag,"revision");
        tag.m_128350_("heart",MagicData.getPlayerMagicData(p).getSyncedData().getHeartstopAccumulatedDamage());
        states.computeIfAbsent(p,k->new State()).dirty=true;
        flush(p);
    }
    static void paid(ServerPlayer p,Debts.Ledger ledger) {
        increment(book(p),ledger.name());
        changed(p);
    }

    public static boolean inFlight(Player p) {
        if (!Debts.active() || !(p instanceof ServerPlayer sp)) return false;
        State st=states.get(sp);
        if (st==null || st.depth==0) return false;
        st.dirty=true;
        return true;
    }
    public static void flush(ServerPlayer p) {
        State st=states.get(p);
        if (st==null || !st.dirty || st.depth!=0 || st.writing) return;
        var server=p.m_20194_();
        if (server==null || !server.m_18695_() || server.m_6846_().m_11259_(p.m_20148_())!=p || p.m_213877_()) return;
        st.writing=true;
        try {
            ((LifeIoMixin)(Object)server.m_6846_()).coco$storage().m_78433_(p);
            if (st.dirty) System.err.println("COCO_STORE_ERROR unconfirmed save "+p.m_20148_());
        } finally { st.writing=false; }
    }

    /** Keep the previous .dat readable until the forced, complete replacement can be renamed over it. */
    public static void replace(Player p,Path current,Path staged,Path previous) throws IOException {
        try {
            try (var file=FileChannel.open(staged,StandardOpenOption.WRITE)) { file.force(true); }
            if (Files.exists(current)) {
                Path copy=Files.createTempFile(current.getParent(),"coco-",".previous");
                try {
                    Files.copy(current,copy,REPLACE_EXISTING);
                    Files.move(copy,previous,ATOMIC_MOVE,REPLACE_EXISTING);
                } finally { Files.deleteIfExists(copy); }
            }
            Files.move(staged,current,ATOMIC_MOVE,REPLACE_EXISTING);
            State st=states.get(p);
            if (st!=null) st.dirty=false;
        } catch(IOException ex) {
            System.err.println("COCO_STORE_ERROR "+p.m_20148_()+" "+ex);
            throw ex;
        }
    }

    public static void mirror(ServerPlayer p,Object value) {
        if (!Debts.active() || !(value instanceof LifePromiseMixin entry)) return;
        var tag=new CompoundTag();
        tag.m_128347_("damage",entry.coco$damage());
        tag.m_128347_("heal",entry.coco$heal());
        book(p).m_128365_(PROMISE,tag);
        changed(p);
    }
    public static void settled(ServerPlayer p) {
        if (!tracked(p) || !book(p).m_128441_(PROMISE)) return;
        book(p).m_128473_(PROMISE);
        changed(p);
    }
    // A server restart (or leave while removed) drops the host map. Apply the normal logout net once.
    private static void resume(ServerPlayer p) {
        if (!tracked(p) || !p.m_6084_()) return;
        try (var tx=scope(p)) {
            var tag=book(p);
            float heart=tag.m_128457_("heart");
            if (heart>0) {
                if (p.m_21023_(MobEffectRegistry.HEARTSTOP.get()))
                    MagicData.getPlayerMagicData(p).getSyncedData().setHeartstopAccumulatedDamage(heart);
                else {
                    MagicData.getPlayerMagicData(p).getSyncedData().setHeartstopAccumulatedDamage(0);
                    withdraw(p,Debts.Ledger.HEART,heart);
                }
            }
            if (tag.m_128441_(PROMISE)) {
                var promise=tag.m_128469_(PROMISE);
                double net=promise.m_128459_("heal")-promise.m_128459_("damage");
                settled(p);
                if (net>0) p.m_5634_((float)net);
                if (net<0) withdraw(p,Debts.Ledger.PROMISE,(float)-net);
            }
        }
    }
    private static void withdraw(ServerPlayer p,Debts.Ledger ledger,float amount) {
        Debts.collect(p,DamageSources.get(p.m_9236_(),ledger.key),amount,ledger);
    }
    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) resume(p);
    }
    private static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) resume(p);
    }

    public static void death(ServerPlayer p) {
        if (!Debts.active()) return;
        var data=p.getPersistentData();
        if (!tracked(p) && !data.m_128441_(PEND) && !data.m_128441_(Debts.RETRIES)
                && !(Compatibility.strain() && Strain.pending(p))
                && MagicData.getPlayerMagicData(p).getSyncedData().getHeartstopAccumulatedDamage()==0) return;
        var tag=book(p);
        if (tag.m_128471_("closed")) return;
        tag.m_128379_("closed",true);
        tag.m_128350_("closedHeart",tag.m_128457_("heart"));
        if (Compatibility.strain()) tag.m_128350_("closedStrain",Strain.balance(p));
        if (tag.m_128441_(PROMISE)) tag.m_128365_("closedPromise",tag.m_128469_(PROMISE));
        for (String key:new String[]{PEND,Debts.RETRIES})
            if (data.m_128441_(key)) tag.m_128365_(key,data.m_128469_(key).m_6426_());
        tag.m_128473_(PROMISE);
        clear(p);
        changed(p);
    }

    private static void clear(ServerPlayer p) {
        for (String key:new String[]{PEND,Debts.RETRIES,Debts.ROUNDING}) p.getPersistentData().m_128473_(key);
        if (Compatibility.strain()) Strain.clear(p);
        MagicData.getPlayerMagicData(p).getSyncedData().setHeartstopAccumulatedDamage(0);
    }
    private static void clonePlayer(PlayerEvent.Clone e) {
        if (!Debts.active() || !(e.getEntity() instanceof ServerPlayer p)) return;
        var old=e.getOriginal().getPersistentData();
        if (!e.isWasDeath()) {
            for (String key:new String[]{KEY,PEND,Debts.RETRIES,Debts.ROUNDING})
                if (old.m_128441_(key)) p.getPersistentData().m_128365_(key,old.m_128423_(key).m_6426_());
        } else if (old.m_128441_(KEY)) {
            clear(p);
            var prior=old.m_128469_(KEY).m_6426_();
            prior.m_128473_("previous");
            var next=new CompoundTag();
            next.m_128356_("life",prior.m_128454_("life")+1);
            next.m_128365_("previous",prior);
            p.getPersistentData().m_128365_(KEY,next);
        }
    }
    private static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && tracked(p)) {
            resume(p);
            changed(p);
        }
    }
}
