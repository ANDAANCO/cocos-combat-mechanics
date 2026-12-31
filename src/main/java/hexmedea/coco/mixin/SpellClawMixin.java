package hexmedea.coco.mixin;

import hexmedea.coco.forge.MobResistance;
import hexmedea.coco.pack.Spells;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The claw merges physical and magical damage before hurt. Convert just the magical half here. */
@Pseudo
@Mixin(targets="hexmedea.lagoon.SoulMagic",remap=false)
abstract class SpellClawMixin {
    @Redirect(method="*",require=0,at=@At(value="INVOKE",
        target="Lio/redspace/ironsspellbooks/damage/DamageSources;getResist(Lnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/spells/SchoolType;)F"))
    private static float coco$claw(LivingEntity target,SchoolType school) {
        if (Spells.owns(target)) return 1;
        float factor=DamageSources.getResist(target,school);
        return MobResistance.eligible(target) ? MobResistance.factor(target,factor) : factor;
    }
}
