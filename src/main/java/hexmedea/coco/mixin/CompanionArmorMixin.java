package hexmedea.coco.mixin;

import hexmedea.aghanim.catalog.ItemDefinition.Stat;
import hexmedea.coco.forge.MobResistance;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The host publishes personal armor and aura armor together. Keep only the host's personal amount. */
@Pseudo
@Mixin(targets="hexmedea.aghanim.equipment.EquipmentAttributes",remap=false)
abstract class CompanionArmorMixin {
    // An aura-only refresh also clears stale gear when a unit stops wearing accessories.
    @Inject(method="applyCompanion",at=@At("RETURN"),require=1)
    private static void coco$clear(LivingEntity entity,Map<Stat,Double> merged,CallbackInfo ci) {
        if (entity instanceof MobResistance.PersonalGear gear) gear.coco$gearArmor(0);
    }

    // applyCarrier calls applyCompanion first. Restore only the personal term after it returns.
    @Inject(method="applyCarrier",at=@At("RETURN"),require=1)
    private static void coco$personal(LivingEntity entity,Map<Stat,Double> personal,Map<Stat,Double> aura,CallbackInfo ci) {
        if (entity instanceof MobResistance.PersonalGear gear) gear.coco$gearArmor(personal.getOrDefault(Stat.ARMOR,0d));
    }
}
