package hexmedea.coco.forge;

import hexmedea.coco.Calculate;
import static hexmedea.coco.Mitigation.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Forge 1.20.1 bridge. No guessing from school names, proc tags or fallback damage. */
public final class PlayerDefense {
    public enum Mode { OFF, SHADOW, VANILLA, PACK }
    public static volatile Mode mode = Mode.OFF;
    private static final ResourceLocation OAK = ResourceLocation.fromNamespaceAndPath("irons_spellbooks","oakskin");
    private PlayerDefense() {}
    public interface OakFallback {
        float coco$originalFactor(int amplifier, net.minecraft.world.entity.LivingEntity entity);
    }

    // Reuse the mod's exact cast power / elixir formula only on the vanilla error path.
    public static float vanillaAmount(Player player,float input) {
        var oak = ForgeRegistries.MOB_EFFECTS.getValue(OAK);
        if (oak instanceof OakFallback cost) {
            var effect = player.m_21124_(oak);
            if (effect != null) return input * cost.coco$originalFactor(effect.m_19564_(),player);
        }
        return input;
    }

    // Reuse native reductions without replaying hurt callbacks or charging armor twice.
    public static float fallbackArmor(Player p,DamageSource source,float amount) {
        float base=vanillaAmount(p,amount);
        if (!wearsArmor(source)) return base;
        float toughness=(float)p.m_21133_(Attributes.f_22285_);
        return net.minecraft.world.damagesource.CombatRules.m_19272_(base,p.m_21230_(),
            Float.isFinite(toughness) ? Math.max(0,toughness) : 0);
    }

    public static boolean magic(DamageSource source) {
        return source.m_276093_(DamageTypes.f_268515_) || source.m_276093_(DamageTypes.f_268530_);
    }
    public static boolean settling() {
        return mode==Mode.PACK || mode==Mode.VANILLA;
    }
    public static boolean supports(Player player, DamageSource source) {
        return player instanceof ServerPlayer && !source.m_269533_(DamageTypeTags.f_268738_);
    }
    public static boolean wearsArmor(DamageSource source) {
        return !source.m_269533_(DamageTypeTags.f_268490_);
    }
    public static double raw(Player p, Attribute attr) {
        return raw(p,attr,null);
    }
    public static double raw(Player p, Attribute attr, java.util.UUID excluded) {
        return rawAttribute(p,attr,excluded);
    }
    static double rawAttribute(net.minecraft.world.entity.LivingEntity p, Attribute attr, java.util.UUID excluded) {
        AttributeInstance stats = p.m_21051_(attr);
        if (stats == null) throw new IllegalArgumentException("missing attribute");
        double base = stats.m_22115_();
        for (var mod : stats.m_22104_(Operation.ADDITION)) if (!mod.m_22209_().equals(excluded)) base += mod.m_22218_();
        double result = base;
        for (var mod : stats.m_22104_(Operation.MULTIPLY_BASE)) result += base*mod.m_22218_();
        for (var mod : stats.m_22104_(Operation.MULTIPLY_TOTAL)) result *= 1+mod.m_22218_();
        return result + (stats instanceof StatLink link ? link.coco$bonus() : 0);
    }
    public static Result preview(Player player, DamageSource source, float raw) {
        boolean spell = magic(source);
        boolean bypassArmor = !spell && !wearsArmor(source);
        boolean noEffect = source.m_269533_(DamageTypeTags.f_268437_);
        boolean noProtection = noEffect || source.m_269533_(DamageTypeTags.f_268413_);
        boolean noResistance = noEffect || source.m_269533_(DamageTypeTags.f_268630_);
        double armor = spell || bypassArmor ? 0 : raw(player,Attributes.f_22284_);
        double tough = spell || bypassArmor ? 0 : raw(player,Attributes.f_22285_);
        int protection = noProtection ? 0 : EnchantmentHelper.m_44856_(player.m_6168_(),source);
        var buff = player.m_21124_(MobEffects.f_19606_);
        double effect = noResistance || buff == null ? 0 : 3.0*(buff.m_19564_()+1.0);
        var oak = ForgeRegistries.MOB_EFFECTS.getValue(OAK);
        var bark = oak instanceof OakFallback || mode==Mode.SHADOW && oak!=null ? player.m_21124_(oak) : null;
        if (bark != null && !noResistance) effect += 2.0*(bark.m_19564_()+1.0);
        if (spell) armor=PlayerStats.resistance(player);
        Defense def = Defense.of(armor,tough,protection,effect);
        Result result = quote(K10,new Part(raw,spell ? MAGIC : PHYSICAL,def,bypassArmor,noProtection,noResistance));
        if (raw > 0 && ((float)result.damage() <= 0 || !Float.isFinite((float)result.damage())))
            throw new ArithmeticException("unsupported float range");
        return result;
    }
    public static void observe(Player player, DamageSource source, float raw) {
        if (mode == Mode.SHADOW && supports(player,source)) {
            try {
                System.out.println("COCO_SHADOW "+source.m_19385_()+" input="+raw+" "+Calculate.display(preview(player,source,raw)));
            } catch (RuntimeException ex) {
                System.err.println("COCO_SHADOW skipped "+ex.getClass().getSimpleName());
            }
        }
    }
}
