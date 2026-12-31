package hexmedea.coco.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets="hexmedea.aghanim.combat.Dlc1Combat$PromiseLedger",remap=false)
public interface LifePromiseMixin {
    @Accessor("storedDamage") double coco$damage();
    @Accessor("storedHeal") double coco$heal();
}
