package hexmedea.coco.mixin;

import hexmedea.aghanim.combat.NegativeArmor;
import hexmedea.coco.forge.PlayerDefense;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the old per-hit correction and late vulnerability are superseded.
 * The host may still refresh its display and handle unowned damage and mobs. */
@Mixin(value=NegativeArmor.class, remap=false)
abstract class ArmorNegativeMixin {
    @Unique private static boolean coco$ownsArmor(LivingEntity target, DamageSource source) {
        return PlayerDefense.settling() &&
                target instanceof Player p && PlayerDefense.supports(p,source);
    }

    @Inject(method="beforeArmor", at=@At("HEAD"), cancellable=true, require=1, allow=1)
    private static void coco$skipCorrection(LivingHurtEvent hit, CallbackInfo ci) {
        if (coco$ownsArmor(hit.getEntity(),hit.getSource())) ci.cancel();
    }

    @Inject(method="damage", at=@At("HEAD"), cancellable=true, require=1, allow=1)
    private static void coco$skipSecondAmplification(LivingDamageEvent hit, CallbackInfo ci) {
        if (coco$ownsArmor(hit.getEntity(),hit.getSource())) ci.cancel();
    }
}
