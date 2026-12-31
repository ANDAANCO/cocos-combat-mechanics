package hexmedea.coco.mixin;

import hexmedea.coco.pack.Debts;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ServerPlayer.class,remap=false)
abstract class DebtTickMixin {
    @Inject(method="m_8119_",at=@At("TAIL"),require=1,allow=1)
    private void coco$retry(CallbackInfo ci) { ServerPlayer p=(ServerPlayer)(Object)this;
        Debts.retry(p);
        hexmedea.coco.pack.LedgerStore.flush(p);
    }
    // TAIL is after the Forge cancellation return.
    @Inject(method="m_6667_",at=@At("TAIL"),require=1,allow=1)
    private void coco$death(net.minecraft.world.damagesource.DamageSource s, CallbackInfo ci) {
        hexmedea.coco.pack.LedgerStore.death((ServerPlayer)(Object)this);
    }
}
