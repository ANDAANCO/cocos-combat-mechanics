package hexmedea.coco.pack;

import hexmedea.aghanim.AghanimAccessories;
import hexmedea.aghanim.equipment.AccessoryBarriers.Kind;
import hexmedea.coco.mixin.EquipmentCallMixin;
import hexmedea.coco.forge.ArmorWear;
import net.minecraft.world.item.ItemStack;
import hexmedea.coco.mixin.WardMixin;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;

/** A synchronous hit owns its event and its payment. Child hits finish before parent balances are read. */
public final class Payment implements AutoCloseable {
    private static final ThreadLocal<Payment> ACTIVE = new ThreadLocal<>();
    private final Payment parent;
    private final Player player;
    private final DamageSource source;
    private Incoming plan;
    private ItemStack[] armor;
    private LivingDamageEvent event;
    private boolean equipment, accepted;

    public Payment(Player p, DamageSource s) {
        player=p; source=s; parent=ACTIVE.get(); ACTIVE.set(this);
    }
    @Override public void close() {
        if (parent == null) ACTIVE.remove(); else ACTIVE.set(parent);
    }
    public static boolean owns(LivingEntity p,DamageSource s) {
        var hit=ACTIVE.get();
        return hit!=null && hit.player==p && hit.source==s;
    }
    public static boolean deferEquipment(LivingDamageEvent e) {
        var hit=ACTIVE.get();
        if (hit==null || hit.event!=e || hit.accepted) return false;
        hit.equipment=true;
        return true;
    }
    public static boolean paid(LivingDamageEvent e) {
        var hit=ACTIVE.get();
        return hit!=null && hit.event==e && hit.accepted;
    }
    public static float preview(float amount) {
        var hit=ACTIVE.get();
        if(!Float.isFinite(amount) || !(amount>0))return 0;
        return hit.prepare(Incoming.quoteHit(hit.player,hit.source,amount));
    }
    public static float fallback(float reduced) {
        var hit=ACTIVE.get();
        if (!(reduced>0) || !Float.isFinite(reduced)) return 0;
        return hit.prepare(Incoming.fallback(hit.source,reduced));
    }
    private float prepare(Incoming incoming) {
        plan=incoming;
        if (plan.wearingShare()>0) armor=ArmorWear.snapshot(player);
        return plan.total();
    }

    public static float finish(float amount) {
        var hit=ACTIVE.get();
        if(hit.plan==null || hit.event!=null)return 0;
        // Same post as ForgeHooks.onLivingDamage, retaining the cancellation bit that Forge maps to zero.
        var e=new LivingDamageEvent(hit.player,hit.source,amount);
        hit.event=e;
        if(MinecraftForge.EVENT_BUS.post(e) || !hit.player.m_6084_() || !Float.isFinite(e.getAmount()))return 0;
        hit.accepted=true;
        return hit.commit(e);
    }
    private float commit(LivingDamageEvent e) {
        var eq=AghanimAccessories.equipmentInstance();
        var layers=((WardMixin)(Object)eq.barriers()).coco$current(player);
        double input=Math.max(0,e.getAmount());
        double left=input;
        if(layers!=null && input>0) {
            double scale=input/(plan.physical()+plan.magic()+plan.common());
            double physical=plan.physical()*scale,magic=plan.magic()*scale;
            left=plan.common()*scale;
            if(physical>0) left+=WardMixin.coco$spend(player,layers,Kind.PHYSICAL,physical,physical,source);
            if(magic>0) left+=WardMixin.coco$spend(player,layers,Kind.MAGIC,magic,magic,source);
        }
        float absorption=player.m_6103_();
        double spend=Math.min(left,Math.max(0,absorption));
        if(spend>0)player.m_7911_((float)(absorption-spend));
        left-=spend;
        if(layers!=null && left>0)left=WardMixin.coco$spend(player,layers,Kind.ALL,input,left,source);
        e.setAmount((float)left);
        if(equipment)((EquipmentCallMixin)(Object)eq).coco$apply(e);
        if (e.isCanceled() || !Float.isFinite(e.getAmount())) return 0;
        float exposed=Math.max(0,e.getAmount());
        ArmorWear.charge(player,source,armor,exposed*plan.wearingShare());
        return Debts.defer(player,source,exposed);
    }
}
