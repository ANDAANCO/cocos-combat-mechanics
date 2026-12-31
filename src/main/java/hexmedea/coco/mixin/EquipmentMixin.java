package hexmedea.coco.mixin;

import hexmedea.aghanim.equipment.EquipmentRuntime;
import hexmedea.coco.pack.Payment;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Delay this mutating listener until the whole event bus accepts the hit. */
@Mixin(value=EquipmentRuntime.class,remap=false)
abstract class EquipmentMixin {
    @Inject(method="settleDamage",at=@At("HEAD"),cancellable=true,require=1)
    private void coco$finishLast(LivingDamageEvent e,CallbackInfo ci) {
        if (Payment.deferEquipment(e)) ci.cancel();
    }

}
