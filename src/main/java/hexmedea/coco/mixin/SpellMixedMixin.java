package hexmedea.coco.mixin;

import hexmedea.coco.pack.Spells;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The mixed producer feeds two equal halves. Keep both raw for a single split and resource payment. */
@Pseudo
@Mixin(targets="hexmedea.lagoon.AbyssDemon",remap=false)
abstract class SpellMixedMixin {
    @Redirect(method="releaseStrike",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/damagesource/CombatRules;m_19272_(FFF)F"))
    private float coco$mixed(float half,float armor,float toughness,@Local(index=4) LivingEntity target) {
        return Spells.owns(target) ? half : CombatRules.m_19272_(half,armor,toughness);
    }
}
