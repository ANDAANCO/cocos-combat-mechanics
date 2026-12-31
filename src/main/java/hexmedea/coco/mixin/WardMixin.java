package hexmedea.coco.mixin;

import hexmedea.aghanim.equipment.AccessoryBarriers;
import hexmedea.aghanim.equipment.AccessoryBarriers.Kind;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.*;

/** Use the original validity checks, layer limits, expiry and visual feedback. */
@Mixin(value=AccessoryBarriers.class,remap=false)
public interface WardMixin {
    @Invoker("current") LinkedHashMap<UUID,?> coco$current(LivingEntity p);
    @Invoker("absorb") static double coco$spend(LivingEntity p, Map<UUID,?> pool, Kind kind,
                     double incoming, double left, DamageSource s) { throw new AssertionError(); }
}
