package hexmedea.coco.mixin;

import hexmedea.coco.pack.Spells;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The aura collector computes all pulse amounts in an instance method before delivery. */
@Pseudo
@Mixin(targets="hexmedea.aghanim.combat.CombatAuras",remap=false)
abstract class SpellAuraMixin {
    @Redirect(method="collect",require=0,at=@At(value="INVOKE",
        target="Lio/redspace/ironsspellbooks/damage/DamageSources;getResist(Lnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/spells/SchoolType;)F"))
    private float coco$collect(LivingEntity target,SchoolType school) {
        return Spells.producerFactor(target,school);
    }
}
