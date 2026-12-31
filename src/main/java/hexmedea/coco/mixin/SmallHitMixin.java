package hexmedea.coco.mixin;

import hexmedea.coco.forge.PlayerDefense;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** HaC. Keep charm cancellation and both equipment multipliers.
 * Only the last two comparisons test whether a nonzero hit should be discarded. */
@Mixin(targets="defeatedcrow.hac.core.event.CharmTriggerEvent",remap=false)
abstract class SmallHitMixin {
    @ModifyConstant(method="onHurt",constant={@Constant(floatValue=.5f,ordinal=2),@Constant(floatValue=.5f,ordinal=3)},
        require=2,allow=2)
    private static float coco$positive(float threshold,LivingHurtEvent hit) {
        return PlayerDefense.settling() && hit.getEntity() instanceof Player p && PlayerDefense.supports(p,hit.getSource()) ? Float.MIN_VALUE : threshold;
    }
}
