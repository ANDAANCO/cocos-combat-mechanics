package hexmedea.coco.mixin;

import hexmedea.coco.pack.Debts;
import hexmedea.coco.pack.Payment;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Leave the independent fire equipment logic in onBeforeDamageTaken intact. */
@Mixin(targets="io.redspace.ironsspellbooks.player.ServerPlayerEvents",remap=false)
abstract class DebtHeartEventMixin {
    @Redirect(method="onBeforeDamageTaken",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;m_21023_(Lnet/minecraft/world/effect/MobEffect;)Z"))
    private static boolean coco$postpone(LivingEntity p,MobEffect effect,LivingDamageEvent hit) {
        return !(Debts.active() && (Payment.owns(p,hit.getSource()) || hit.getSource().m_276093_(net.minecraft.world.damagesource.DamageTypes.f_286979_))) && p.m_21023_(effect);
    }
}
