package hexmedea.coco.forge;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import io.redspace.ironsspellbooks.setup.PacketDistributor;
import net.minecraft.server.level.ServerPlayer;

/** Loaded only if Iron's Spells is present. Its own timer handles natural regeneration. */
final class StatMana {
    static void clamp(ServerPlayer p) {
        var magic=MagicData.getPlayerMagicData(p);
        int max=Math.max(0,(int)p.m_21133_(AttributeRegistry.MAX_MANA.get()));
        if (magic!=null && magic.getMana()>max) {
            magic.setMana(max);
            if (p.f_8906_!=null) PacketDistributor.sendToPlayer(p,new SyncManaPacket(magic));
        }
    }
}
