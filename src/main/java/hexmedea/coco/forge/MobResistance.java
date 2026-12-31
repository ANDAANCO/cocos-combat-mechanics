package hexmedea.coco.forge;

import hexmedea.coco.BirthResistance;
import hexmedea.coco.pack.Spells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Every server-side non-player can use its current stable armor from the first hit onward. */
public final class MobResistance {
    private static final String KEY="coco_combat_mob_resistance";
    private MobResistance() {}

    /** Equipment and its derived agility bonus, before the host merges auras into the same modifier. */
    public interface PersonalGear {
        double coco$gearArmor();
        void coco$gearArmor(double value);
    }

    public static boolean eligible(LivingEntity e) {
        if (!Compatibility.MOB_RESISTANCE || !PlayerDefense.settling() ||
                e instanceof Player || !(e.m_9236_() instanceof ServerLevel)) return false;
        // Leave old spawn data intact for rollback. Unknown schemas still belong to their writer.
        var data=e.getPersistentData();
        return !data.m_128441_(KEY) || data.m_128425_(KEY,10) && data.m_128469_(KEY).m_128451_("schema")==1;
    }

    static double armor(LivingEntity e) {
        try { return StableArmor.read(e); }
        catch (RuntimeException | LinkageError invalid) {
            // A third-party slot can be unavailable during loading. Keep innate armor and live spell resistance.
            System.err.println("COCO_MOB_SKIP "+e.m_6095_()+" "+invalid.getClass().getSimpleName());
            var stat=e.m_21051_(net.minecraft.world.entity.ai.attributes.Attributes.f_22284_);
            return stat==null || !Double.isFinite(stat.m_22115_()) ? 0 : Math.max(0,stat.m_22115_());
        }
    }

    /** Live generic reading for probes and other mods. A school's fraction is resolved per hit. */
    public static BirthResistance snapshot(LivingEntity e) {
        if (!eligible(e)) return null;
        double nativeFactor=Compatibility.spells() ? Spells.nativeFactor(e,null) : 1;
        if (!Double.isFinite(nativeFactor) || nativeFactor<0) return null;
        return BirthResistance.convert(armor(e),nativeFactor);
    }

    public static boolean handles(LivingEntity e, DamageSource source) {
        return !source.m_269533_(DamageTypeTags.f_268738_) && eligible(e) && Spells.isSpell(source);
    }

    public static float factor(LivingEntity e,float nativeFactor) {
        if (!Float.isFinite(nativeFactor) || nativeFactor<0) return nativeFactor;
        return (float)BirthResistance.convert(armor(e),nativeFactor).factor(nativeFactor);
    }

    /** Only replace the armor stage. Leave protection, absorption and later effects to their owners. */
    public static float magicDamage(LivingEntity e, DamageSource source, float amount) {
        if (e instanceof Player || !(amount>0) || !Float.isFinite(amount)
                || source.m_269533_(DamageTypeTags.f_268738_)) return -1;
        boolean iron=Compatibility.spells();
        if (!(iron ? Spells.isSpell(source) : PlayerDefense.magic(source)) || !eligible(e)) return -1;
        float nativeFactor=iron ? Spells.nativeFactor(e,source) : 1;
        if (!Float.isFinite(nativeFactor) || nativeFactor<0) return -1;
        double value=(double)amount*factor(e,nativeFactor);
        return value>Float.MAX_VALUE ? -1 : value==0 ? 0 : Math.max(Float.MIN_VALUE,(float)value);
    }
}
