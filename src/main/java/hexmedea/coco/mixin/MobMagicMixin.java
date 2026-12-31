package hexmedea.coco.mixin;

import hexmedea.coco.forge.MobResistance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replace only the armor stage of a recognized magical hit. Physical damage keeps the host's armor path. */
@Mixin(value=LivingEntity.class,remap=false)
abstract class MobMagicMixin implements MobResistance.PersonalGear {
    @org.spongepowered.asm.mixin.Unique private double coco$gear;
    @Override public double coco$gearArmor() { return coco$gear; }
    @Override public void coco$gearArmor(double value) { coco$gear=value; }

    @Inject(method="m_21161_",at=@At("HEAD"),cancellable=true,require=1,allow=1)
    private void coco$mobMagic(DamageSource source,float amount,CallbackInfoReturnable<Float> result) {
        float damage=MobResistance.magicDamage((LivingEntity)(Object)this,source,amount);
        if (damage>=0) result.setReturnValue(damage);
    }
}
