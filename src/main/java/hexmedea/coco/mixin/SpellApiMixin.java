package hexmedea.coco.mixin;

import hexmedea.coco.pack.Spells;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

/** Keep SpellDamageEvent and the existing nested lifesteal context intact. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.damage.DamageSources",remap=false)
abstract class SpellApiMixin {
    @Redirect(method="applyDamage",require=1,allow=1,at=@At(value="INVOKE",
        target="Lio/redspace/ironsspellbooks/damage/DamageSources;getResist(Lnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/spells/SchoolType;)F"))
    private static float coco$api(LivingEntity target,SchoolType school,Entity entity,float input,DamageSource source) {
        if (Spells.redirect(target,source)) return 1;
        return DamageSources.getResist(target,school);
    }

    @WrapOperation(method="applyDamage",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean coco$dispatch(LivingEntity target,DamageSource source,float input,Operation<Boolean> original) {
        return Spells.nativeHit(target,source,()->original.call(target,source,input));
    }

    // Ordinal 0 feeds lifesteal. Ordinal 1 applies summon damage and must keep the raw amount.
    @Redirect(method="postHitEffects",require=1,allow=1,at=@At(value="INVOKE",ordinal=0,
        target="Lnet/minecraftforge/event/entity/living/LivingHurtEvent;getAmount()F"))
    private static float coco$credit(LivingHurtEvent hit) {
        return hit.getAmount()*Spells.lifestealFactor(hit.getEntity(),hit.getSource());
    }
}
