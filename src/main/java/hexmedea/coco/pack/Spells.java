package hexmedea.coco.pack;

import hexmedea.aghanim.combat.AttackAfflictions;
import hexmedea.coco.forge.PlayerDefense;
import hexmedea.coco.forge.Compatibility;
import hexmedea.coco.forge.MobResistance;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;

/** Pack-only boundary between upstream damage producers and the shared resistance calculation. */
public final class Spells {
    private Spells() {}
    public interface SchoolStats { Attribute coco$resistance(); }

    // The producer gives these damage types a school but does not construct a SpellDamageSource.
    // The remaining carriers here are school-neutral even if their name or tags suggest an element.
    private static ResourceKey<DamageType> type(String ns, String path) {
        return ResourceKey.m_135785_(Registries.f_268580_, ResourceLocation.fromNamespaceAndPath(ns, path));
    }
    private static final String ACCESS = "aghanim_accessories";
    private static final ResourceKey<DamageType> FIRE = type(ACCESS,"cloak_burn");
    private static final ResourceKey<DamageType> SHOCK = type(ACCESS,"static_discharge");
    private static final ResourceKey<DamageType> STORM = type(ACCESS,"aura_lightning");
    private static final java.util.Set<ResourceKey<DamageType>> MAGIC = java.util.Set.of(
        DamageTypes.f_268515_, DamageTypes.f_268530_, FIRE, SHOCK, STORM, type(ACCESS,"guard_magic"),
        type(ACCESS,"spell_proc"), type(ACCESS,"aura_burn"), type(ACCESS,"summer_venom"),
        type("star_dragon","mirror"), type("star_dragon","pulse"), type("star_dragon","storm"));

    public static boolean carrier(DamageSource s) { return s instanceof SpellDamageSource; }

    public static boolean isSpell(DamageSource source) {
        return source instanceof SpellDamageSource || source.m_269150_().m_203543_().filter(MAGIC::contains).isPresent();
    }

    private static SchoolType school(DamageSource source) {
        if (source instanceof SpellDamageSource spell && spell.spell() != null) return spell.spell().getSchoolType();
        if (source.m_276093_(FIRE)) return SchoolRegistry.FIRE.get();
        if (source.m_276093_(SHOCK) || source.m_276093_(STORM)) return SchoolRegistry.LIGHTNING.get();
        return null;
    }

    private static double bonus(Player player, Attribute stat) {
        return stat == null || player.m_21051_(stat) == null ? 0 : PlayerDefense.raw(player,stat)-1;
    }

    public static double resistance(Player player, DamageSource source) {
        Attribute common = AttributeRegistry.SPELL_RESIST.get();
        Attribute schoolStat = school(source) instanceof SchoolStats s ? s.coco$resistance() : null;
        return hexmedea.coco.forge.PlayerStats.resistance(player) + (schoolStat == common ? 0 : 100*bonus(player,schoolStat));
    }

    /** The old dispatcher added ten percentage points to the multiplier, independent of its value. */
    public static double extra(Player player, DamageSource source) {
        return Compatibility.afflictions() && AttackAfflictions.vulnerable(player) ? 0.10 : 0;
    }

    public static boolean owns(LivingEntity target) {
        return PlayerDefense.settling() && target instanceof ServerPlayer;
    }

    public static float nativeFactor(LivingEntity target,DamageSource source) {
        if (target.m_21051_(AttributeRegistry.SPELL_RESIST.get())==null) return 1;
        return DamageSources.getResist(target,source==null ? null : school(source));
    }

    public static boolean redirect(LivingEntity target,DamageSource source) {
        return owns(target) ? PlayerDefense.supports((Player)target,source) : MobResistance.handles(target,source);
    }

    /** Only verified magic producers defer their multiplier to the armor stage. Queries stay native. */
    public static float producerFactor(LivingEntity target, SchoolType school) {
        return owns(target) || MobResistance.eligible(target) ? 1 : DamageSources.getResist(target,school);
    }

    // The old API multiplier also affected built-in lifesteal.
    // Keep the basis local to this dispatch. A direct spell hit carries no such offset.
    private record Credit(LivingEntity target, DamageSource source, float factor) {}
    private static final ThreadLocal<Credit> CREDIT = new ThreadLocal<>();
    public static boolean nativeHit(LivingEntity target, DamageSource source, BooleanSupplier hurt) {
        if (!(source instanceof SpellDamageSource) || !redirect(target,source))
            return hurt.getAsBoolean();
        Credit previous=CREDIT.get();
        CREDIT.set(new Credit(target,source,DamageSources.getResist(target,school(source))));
        try {
            return hurt.getAsBoolean();
        } finally {
            if (previous == null) CREDIT.remove(); else CREDIT.set(previous);
        }
    }

    public static float lifestealFactor(LivingEntity target, DamageSource source) {
        Credit current=CREDIT.get();
        return current != null && current.target == target && current.source == source ? current.factor : 1;
    }
}
