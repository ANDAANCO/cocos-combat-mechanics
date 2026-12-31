package hexmedea.coco.pack;

import hexmedea.aghanim.combat.CombatRuntime;
import hexmedea.aghanim.combat.ProcDamage;
import hexmedea.coco.Mitigation.Defense;
import hexmedea.coco.forge.PlayerDefense;
import hexmedea.coco.mixin.ArmorRulesMixin;
import hexmedea.coco.mixin.ArmorSourceMixin;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Physical inputs only. The numerical core owns both penetration and signed scaling. */
public final class Armor {
    private Armor() {}

    /** The panel displays target-side stats. Penetration and bypass belong to individual hits. */
    public static Panel.Reading panel(Player player) {
        return panel(player,CombatRuntime.current());
    }

    private static Panel.Reading panel(Player player, CombatRuntime combat) {
        // Ignore the host's cached correction even if a tick or a previous hit left it on the player.
        double raw = PlayerDefense.raw(player, Attributes.f_22284_, ArmorRulesMixin.coco$shredId());
        double toughness = PlayerDefense.raw(player, Attributes.f_22285_);
        double shred = ((ArmorSourceMixin)(Object)combat).coco$targetShred(player);
        if (!Double.isFinite(shred) || shred < 0) throw new IllegalArgumentException("invalid shred");
        double net = raw - Math.max(15,raw) * shred;
        if (net < 0 && shred == 0 && !ArmorRulesMixin.coco$global().get()) net = 0;
        return new Panel.Reading(player.m_19879_(),net,Math.max(0,toughness));
    }

    public static Defense read(Player player, DamageSource source, double protection, double effect) {
        CombatRuntime combat = CombatRuntime.current();
        var stats = panel(player,combat);
        double net = stats.armor();
        if (net < 0 && !negativeAllowed(source)) net = 0;
        // The host bridge provides penetration that is multiplicative and independent of
        // positive armor magnitude. Resolve the attack context once at a unit basis.
        double keep = net > 0 ? combat.effectiveArmor(player,source,1f) : 1;
        return new Defense(net,stats.toughness(),protection,effect,0,1-keep);
    }

    private static boolean negativeAllowed(DamageSource source) {
        return source.m_269533_(ArmorRulesMixin.coco$physical())
            && !source.m_269533_(DamageTypeTags.f_268490_) // bypass armor
            && !source.m_269533_(DamageTypeTags.f_268738_) // bypass invulnerability
            && !source.m_269533_(DamageTypeTags.f_268745_) // fire
            && !source.m_269533_(DamageTypeTags.f_268725_) // lightning
            && !source.m_269533_(ArmorRulesMixin.coco$pure())
            && !ProcDamage.magic(source);
    }
}
