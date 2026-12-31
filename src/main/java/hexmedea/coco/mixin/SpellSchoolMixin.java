package hexmedea.coco.mixin;

import hexmedea.coco.pack.Spells;
import java.util.function.Supplier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Keep each school's actual attribute, including third-party schools, without assuming its registry path. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.api.spells.SchoolType",remap=false)
abstract class SpellSchoolMixin implements Spells.SchoolStats {
    @Shadow @Final private Supplier<Attribute> resistanceAttribute;
    @Override public Attribute coco$resistance() { return resistanceAttribute.get(); }
}
