package hexmedea.coco.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Use the normal server equipment update so a second hit this tick sees the broken slot. */
@Mixin(value=LivingEntity.class,remap=false)
public interface WearRefreshMixin {
    @Invoker("m_21315_") void coco$refreshWornItems();
}
