package hexmedea.coco.pack;

import com.gametechbc.traveloptics.api.utils.TOCapabilityHelper;
import com.gametechbc.traveloptics.init.TravelopticsEffects;
import com.gametechbc.traveloptics.util.TravelopticsDamageTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/** Loaded only when the TravelOptics handler and its ledger API are available. */
final class Strain {
    private Strain() {}
    static final ResourceKey<DamageType> TYPE = TravelopticsDamageTypes.LINGERING_STRAIN;

    static boolean defer(ServerPlayer player, DamageSource source, float net) {
        if (source.m_269533_(DamageTypeTags.f_268738_) || source.m_276093_(TYPE)
                || !player.m_21023_(TravelopticsEffects.LINGERING_STRAIN.get())) return false;
        float previous = balance(player);
        TOCapabilityHelper.addLingeringStrain(player,net);
        // The host helper is a no-op when the player's capability is absent.
        return balance(player) > previous;
    }

    static boolean pending(ServerPlayer player) { return TOCapabilityHelper.hasLingeringStrain(player); }
    static float balance(ServerPlayer player) { return TOCapabilityHelper.getLingeringStrainDamage(player); }
    static void clear(ServerPlayer player) { TOCapabilityHelper.clearLingeringStrain(player); }
}
