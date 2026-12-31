package hexmedea.coco.mixin;

import hexmedea.coco.forge.StatLink;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The pack reconstructs melee speed from modifiers, bypassing live additions. Keep its
 * hand selection, slowdown and curve, then append the same flat bonus as the attribute. */
@Pseudo
@Mixin(targets="rennaicha.arms.MeleeTempo",remap=false)
abstract class TempoMixin {
    @Redirect(method="cooldown(Lnet/minecraft/world/entity/player/Player;F)F",require=1,allow=1,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/Attribute;m_6740_(D)D"))
    private static double coco$tempo(Attribute axis,double speed,Player player,float upstream) {
        if (axis==Attributes.f_22283_ && player.m_21051_(axis) instanceof StatLink link) speed+=link.coco$bonus();
        return axis.m_6740_(speed);
    }
}
