package hexmedea.coco.mixin;

import hexmedea.coco.forge.PlayerDefense;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Defer the numerical multiplier, preserving the surrounding effect. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.effect.OakskinEffect",remap=false)
abstract class OakMixin implements PlayerDefense.OakFallback {
    @Shadow public static float getReductionAmount(int amplifier, LivingEntity entity) {
        throw new AssertionError("unapplied mixin");
    }

    @Override public float coco$originalFactor(int amplifier, LivingEntity entity) {
        return 1f - getReductionAmount(amplifier,entity);
    }

    @ModifyVariable(method="reduceDamage",at=@At("STORE"),index=4,require=1,allow=1)
    private static float coco$deferOak(float old, LivingHurtEvent event) {
        if (PlayerDefense.settling()
                && event.getEntity() instanceof Player p && PlayerDefense.supports(p,event.getSource())) {
            return 1;
        }
        return old;
    }
}
