package hexmedea.coco.mixin;

import hexmedea.coco.forge.PlayerDefense;
import hexmedea.coco.forge.ArmorWear;
import net.minecraftforge.common.ForgeHooks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * These two adjacent calls in Player.actuallyHurt are verified together.
 * Do not rewrite the event, window, absorption, health, or any attacker side effects.
 */
@Mixin(value = Player.class, remap = false)
abstract class PlayerDefenseMixin extends LivingEntity {
    protected PlayerDefenseMixin(EntityType<? extends LivingEntity> type, Level level) { super(type,level); }

    @org.spongepowered.asm.mixin.injection.Inject(method="m_142642_",at=@At("HEAD"),cancellable=true,require=1)
    private void coco$helmet(DamageSource source,float raw,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (PlayerDefense.settling() && PlayerDefense.supports((Player)(Object)this,source)) ci.cancel();
    }

    @Redirect(method="m_6475_", require=1, allow=1, at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;m_21161_(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float coco$armor(Player p, DamageSource source, float raw) {
        if (PlayerDefense.mode == PlayerDefense.Mode.VANILLA && PlayerDefense.supports(p,source))
            return raw; // defer both reductions to the next instruction
        return m_21161_(source,raw);
    }

    @Redirect(method="m_6475_", require=1, allow=1, at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;m_6515_(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float coco$shared(Player p, DamageSource source, float amount) {
        if (PlayerDefense.mode != PlayerDefense.Mode.VANILLA || !PlayerDefense.supports(p,source))
            return m_6515_(source,amount);
        final float damage;
        try {
            damage = hexmedea.coco.pack.Incoming.damage(p,source,amount);
        } catch (RuntimeException invalid) {
            System.err.println("COCO_FALLBACK "+invalid.getClass().getSimpleName());
            return m_6515_(source,PlayerDefense.fallbackArmor(p,source,amount));
        }
        return damage;
    }

    @Redirect(method="m_6475_",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraftforge/common/ForgeHooks;onLivingDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float coco$pay(LivingEntity entity,DamageSource source,float afterAbsorption) {
        Player player=(Player)entity;
        if (PlayerDefense.mode!=PlayerDefense.Mode.VANILLA || !PlayerDefense.supports(player,source)
                || !PlayerDefense.wearsArmor(source)) return ForgeHooks.onLivingDamage(entity,source,afterAbsorption);
        var stacks=ArmorWear.snapshot(player);
        float exposed=ForgeHooks.onLivingDamage(entity,source,afterAbsorption);
        if (player.m_6084_()) ArmorWear.charge(player,source,stacks,exposed);
        return exposed;
    }
}
