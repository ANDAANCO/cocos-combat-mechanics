package hexmedea.coco.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import hexmedea.coco.pack.LedgerStore;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import hexmedea.coco.pack.Debts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets="hexmedea.aghanim.combat.DamageDebt",remap=false)
abstract class DebtPendulumMixin {
    @Inject(method="defer",at=@At("RETURN"))
    private static void coco$plan(net.minecraft.world.entity.player.Player target,DamageSource source,float before,float next,CallbackInfoReturnable<Float> cir) {
        if (target instanceof ServerPlayer p && cir.getReturnValue()>next) LedgerStore.changed(p);
    }
    @WrapMethod(method="tick")
    private static void coco$finish(ServerPlayer p,Operation<Void> original) {
        try (var tx=LedgerStore.scope(p)) { original.call(p); }
    }
    @Redirect(method="tick",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerPlayer;m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean coco$collect(ServerPlayer p,DamageSource s,float amount) {
        return Debts.collect(p,s,amount,Debts.Ledger.PENDULUM);
    }
}
