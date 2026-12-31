package hexmedea.coco.mixin;

import java.util.Set;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Inspect saved growth without serializing attributes or changing their dirty flags. */
@Mixin(value=AttributeInstance.class,remap=false)
public interface ArmorModifiersMixin {
    @Accessor("f_22091_") Set<AttributeModifier> coco$permanent();
}
