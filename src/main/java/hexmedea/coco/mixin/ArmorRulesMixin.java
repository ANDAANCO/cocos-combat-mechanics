package hexmedea.coco.mixin;

import hexmedea.aghanim.combat.NegativeArmor;
import java.util.UUID;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraftforge.common.ForgeConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Bind to the same rules and tags as the installed negative armor owner. */
@Mixin(value=NegativeArmor.class, remap=false)
public interface ArmorRulesMixin {
    @Accessor("SHRED") static UUID coco$shredId() { throw new AssertionError(); }
    @Accessor("GLOBAL") static ForgeConfigSpec.BooleanValue coco$global() { throw new AssertionError(); }
    @Accessor("PHYSICAL") static TagKey<DamageType> coco$physical() { throw new AssertionError(); }
    @Accessor("PURE") static TagKey<DamageType> coco$pure() { throw new AssertionError(); }
}
