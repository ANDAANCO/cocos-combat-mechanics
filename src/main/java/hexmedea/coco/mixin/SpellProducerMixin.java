package hexmedea.coco.mixin;

import hexmedea.coco.pack.Spells;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Pre-multiplied damage from the installed pack. All these producers feed the same raw-value path. */
@Pseudo
@Mixin(targets={
    "hexmedea.aghanim.combat.CombatRuntime",
    "hexmedea.aghanim.combat.Countermagic",
    "hexmedea.aghanim.combat.DefensivePassives",
    "hexmedea.aghanim.combat.FourRelics",
    "hexmedea.aghanim.combat.ManaStrike",
    "hexmedea.aghanim.combat.SearingSignet",
    "hexmedea.aghanim.combat.StaticCharge",
    "hexmedea.aghanim.combat.TargetedSpellEffects",
    "hexmedea.stardragon.IronCasting"
},remap=false)
abstract class SpellProducerMixin {
    @Redirect(method="*",require=0,at=@At(value="INVOKE",
        target="Lio/redspace/ironsspellbooks/damage/DamageSources;getResist(Lnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/spells/SchoolType;)F"))
    private static float coco$producer(LivingEntity target,SchoolType school) {
        return Spells.producerFactor(target,school);
    }
}
