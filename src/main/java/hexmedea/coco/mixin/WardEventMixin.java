package hexmedea.coco.mixin;
import hexmedea.aghanim.equipment.AccessoryBarriers;
import hexmedea.coco.pack.Payment;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=AccessoryBarriers.class,remap=false)
abstract class WardEventMixin {
    @Inject(method="absorb(Lnet/minecraftforge/event/entity/living/LivingDamageEvent;)V",
        at=@At("HEAD"),cancellable=true,require=1)
    private void coco$alreadyPaid(LivingDamageEvent event,CallbackInfo ci) {
        if (Payment.paid(event)) ci.cancel();
    }
}
