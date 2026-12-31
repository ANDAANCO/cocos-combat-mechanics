package hexmedea.coco.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import hexmedea.coco.pack.Debts;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.damage.ISSDamageTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Own the common removal boundary before the separate recast branch. The verified super hook is empty. */
@Mixin(targets="io.redspace.ironsspellbooks.effect.HeartstopEffect",remap=false)
abstract class DebtHeartMixin {
    @WrapMethod(method="onEffectRemoved")
    private void coco$withdraw(LivingEntity entity,int amplifier,Operation<Void> original) {
        if (!Debts.active() || !(entity instanceof ServerPlayer p)) {
            original.call(entity,amplifier);
            return;
        }
        var data = MagicData.getPlayerMagicData(p).getSyncedData();
        float amount = data.getHeartstopAccumulatedDamage();
        if (amount > 0 && Float.isFinite(amount)) {
            DamageSource source = DamageSources.get(p.m_9236_(),ISSDamageTypes.HEARTSTOP);
            data.setHeartstopAccumulatedDamage(0);
            Debts.collect(p,source,amount,Debts.Ledger.HEART);
        }
    }
}
