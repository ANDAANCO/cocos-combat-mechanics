package hexmedea.coco.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import hexmedea.coco.forge.PlayerDefense;
import hexmedea.coco.pack.Debts;
import hexmedea.coco.pack.Payment;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Forge 47.4.20: keep hurt, tracker, health and outer hooks in place. Move spends behind acceptance. */
@Mixin(value=Player.class,remap=false)
abstract class PackPlayerMixin extends LivingEntity {
    protected PackPlayerMixin(EntityType<? extends LivingEntity> type, Level level){super(type,level);}
    // LivingEntity.hurt can otherwise charge the head again after actuallyHurt, even on a full shield.
    @Inject(method="m_142642_",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private void coco$helmet(DamageSource source,float raw,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (Debts.active() && PlayerDefense.supports((Player)(Object)this,source)) ci.cancel();
    }

    @WrapMethod(method="m_6475_")
    private void coco$transaction(DamageSource s,float d,Operation<Void> original){
        Player p=(Player)(Object)this;
        if (Debts.payIfDue(p,s)) return;
        if (PlayerDefense.mode!=PlayerDefense.Mode.PACK || !PlayerDefense.supports(p,s)) {
            original.call(s,d);
            return;
        }
        try (var tx=hexmedea.coco.pack.LedgerStore.scope(p); Payment hit=new Payment(p,s)) { original.call(s,d); }
    }

    @Redirect(method="m_6475_",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;m_21161_(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float coco$raw(Player p,DamageSource s,float amount){
        return Payment.owns(p,s)?amount:m_21161_(s,amount);
    }
    @Redirect(method="m_6475_",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;m_6515_(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float coco$quote(Player p,DamageSource s,float amount){
        if (!Payment.owns(p,s)) return m_6515_(s,amount);
        try {
            return Payment.preview(amount);
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            // No resources have been spent and the post-hurt input is still available.
            System.err.println("COCO_FALLBACK "+invalid.getMessage());
            return Payment.fallback(m_6515_(s,PlayerDefense.fallbackArmor(p,s,amount)));
        }
    }
    @Redirect(method="m_6475_",require=2,allow=2,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;m_6103_()F"))
    private float coco$deferRead(Player p,DamageSource s,float raw) {
        return Payment.owns(p,s)?0:p.m_6103_();
    }
    @Redirect(method="m_6475_",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;m_7911_(F)V"))
    private void coco$deferWrite(Player p,float value,DamageSource s,float raw) {
        if(!Payment.owns(p,s))p.m_7911_(value);
    }
    @Redirect(method="m_6475_",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraftforge/common/ForgeHooks;onLivingDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float coco$pay(LivingEntity p,DamageSource s,float amount) {
        return Payment.owns(p,s)?Payment.finish(amount):ForgeHooks.onLivingDamage(p,s,amount);
    }
}
