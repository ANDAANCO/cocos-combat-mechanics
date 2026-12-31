package hexmedea.coco.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import hexmedea.coco.pack.LedgerStore;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import hexmedea.aghanim.combat.Countermagic;
import hexmedea.coco.pack.Debts;
import hexmedea.coco.pack.Payment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets="hexmedea.aghanim.combat.Dlc1Combat",remap=false)
abstract class DebtPromiseMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    private static java.util.Map<java.util.UUID,?> PROMISES;

    @Inject(method="suspendFalsePromiseDamage",at=@At("RETURN"))
    private static void coco$liability(Player player,DamageSource source,float before,float after,CallbackInfoReturnable<Float> cir) {
        if (player instanceof ServerPlayer p && after<before && cir.getReturnValue()==before)
            LedgerStore.mirror(p,PROMISES.get(p.m_20148_()));
    }
    @Inject(method="deferFalsePromiseHeal",at=@At("RETURN"))
    private static void coco$credit(LivingEntity entity,float amount,CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof ServerPlayer p && cir.getReturnValue()) LedgerStore.mirror(p,PROMISES.get(p.m_20148_()));
    }
    @WrapMethod(method="settleFalsePromise")
    private static void coco$settlement(ServerPlayer p,Operation<Void> original) {
        try (var tx=LedgerStore.scope(p)) {
            boolean settling=PROMISES.containsKey(p.m_20148_()) && p.m_6084_() && !p.m_213877_();
            if (settling) LedgerStore.settled(p);
            original.call(p);
        }
    }

    // This call is reached only after the host has found an active promise ledger. Its usual caller
    // invokes Countermagic before writing health. A deferred hit skips that health write entirely.
    @Redirect(method="suspendFalsePromiseDamage",require=1,allow=1,at=@At(value="INVOKE",
        target="Ljava/lang/Math;max(FF)F"))
    private static float coco$beforePromise(float floor,float value,Player p,DamageSource source,float before,float after) {
        if (Debts.active() && after == 0 && Payment.owns(p,source))
            return Countermagic.fallback(p,source,before,after);
        return Math.max(floor,value);
    }

    @ModifyConstant(method="settleFalsePromise",constant={@Constant(doubleValue=.01),@Constant(doubleValue=-.01)},
        require=2,allow=2)
    private static double coco$net(double original) {
        return Debts.active() ? 0 : original;
    }

    // This source already bypasses cooldown. Keep the previous window for the next ordinary attack.
    @WrapWithCondition(method="settleFalsePromise",require=1,allow=1,at=@At(value="INVOKE",
        target="Lhexmedea/aghanim/combat/Dlc1Combat;clearInvulnerability(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static boolean coco$keepWindow(LivingEntity p) { return !Debts.active(); }

    @Redirect(method="settleFalsePromise",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerPlayer;m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean coco$collect(ServerPlayer p,DamageSource s,float amount) {
        return Debts.collect(p,s,amount,Debts.Ledger.PROMISE);
    }
}
