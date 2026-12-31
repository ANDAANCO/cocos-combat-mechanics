package hexmedea.coco.mixin;

import hexmedea.coco.pack.Debts;
import hexmedea.coco.pack.Payment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.gametechbc.traveloptics.effects.lingering_strain.LingeringStrainHandler",remap=false)
abstract class DebtStrainMixin {
    @Inject(method="onLivingDamage",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void coco$postpone(LivingDamageEvent hit,CallbackInfo ci) {
        if (Debts.active() && Payment.owns(hit.getEntity(),hit.getSource())) ci.cancel();
    }

    @Inject(method="onLivingDeath",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private static void coco$confirmedDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event,CallbackInfo ci) {
        if (Debts.active() && event.getEntity() instanceof ServerPlayer) ci.cancel();
    }

    @Redirect(method="tickPendingStrain",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerPlayer;m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean coco$collect(ServerPlayer p,DamageSource s,float amount) {
        return Debts.collect(p,s,amount,Debts.Ledger.STRAIN);
    }
}
