package hexmedea.coco.mixin;

import hexmedea.aghanim.combat.CombatRuntime;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Read the aggregate from its owner, including timed marks, auras and stacks. */
@Mixin(value=CombatRuntime.class, remap=false)
public interface ArmorSourceMixin {
    @Invoker("targetShred") double coco$targetShred(LivingEntity target);
}
