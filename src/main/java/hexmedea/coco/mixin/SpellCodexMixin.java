package hexmedea.coco.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import hexmedea.coco.pack.Spells;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="jp.aquafactory.apprenticecodex.utility.CombatTools",remap=false)
abstract class SpellCodexMixin {
    // CombatTools replaces the source argument with a SpellDamageSource only for spells.
    @WrapOperation(method="applyDamageInternal",require=1,allow=1,at=@At(value="INVOKE",
        target="Ljp/aquafactory/apprenticecodex/utility/CombatTools;getResistAttribute(Lnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/spells/SchoolType;)F"))
    private static float coco$codex(LivingEntity target,SchoolType school,Operation<Float> original,
                                     @Local(argsOnly=true) DamageSource source) {
        if (Spells.isSpell(source) && Spells.redirect(target,source)) return 1;
        return original.call(target,school);
    }

    // Keep the original lifesteal basis in both normal and compatibility dispatch branches.
    @WrapOperation(method="applyDamageInternal",require=1,at=@At(value="INVOKE",
        target="Ljp/aquafactory/apprenticecodex/utility/CombatTools;hurtCombatTarget(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean coco$codexHit(Entity target,DamageSource source,float amount,Operation<Boolean> original) {
        if (target instanceof LivingEntity p)
            return Spells.nativeHit(p,source,()->original.call(p,source,amount));
        return original.call(target,source,amount);
    }
}
