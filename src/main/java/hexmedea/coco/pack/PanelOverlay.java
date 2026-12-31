package hexmedea.coco.pack;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="coco_combat",value=Dist.CLIENT)
public final class PanelOverlay {
    private static final ResourceLocation ICONS =
        ResourceLocation.fromNamespaceAndPath("minecraft","textures/gui/icons.png");
    private static LocalPlayer owner;
    private static String label;
    private static int updated;

    @SubscribeEvent
    public static void receive(Panel.Arrival packet) {
        var mc = Minecraft.m_91087_();
        var listener = mc.m_91403_();
        if (listener == null || listener.m_104910_() != packet.connection || mc.f_91074_ == null
            || mc.f_91074_.m_19879_() != packet.reading.entity()) return;
        owner = mc.f_91074_;
        label = I18n.m_118938_("coco_combat.hud.bar", packet.reading.armorValue(), packet.reading.toughnessValue());
        updated = owner.f_19797_;
    }

    private static void clear() {
        owner = null;
        label = null;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { clear(); }
    @SubscribeEvent public static void clone(ClientPlayerNetworkEvent.Clone e) { clear(); }
    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if (e.getLevel().m_5776_()) clear();
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void render(RenderGuiOverlayEvent.Pre event) {
        if (owner == null || !event.getOverlay().id().equals(VanillaGuiOverlay.ARMOR_LEVEL.id())) return;
        var mc = Minecraft.m_91087_();
        if (mc.f_91074_ != owner || owner.f_19797_ - updated > 200) {
            clear();
            return;
        }
        if (mc.f_91066_.f_92062_ || !(mc.f_91065_ instanceof ForgeGui gui) || mc.f_91072_ == null
            || !gui.shouldDrawSurvivalElements() || mc.m_91288_() != owner) return;

        // Honor the armor slot's 81 x 10 footprint above the active health overlay.
        var g = event.getGuiGraphics();
        int width = mc.f_91062_.m_92895_(label);
        gui.setupOverlayRenderState(true,false);
        g.m_280168_().m_85836_();
        try {
            g.m_280168_().m_252880_(g.m_280182_()/2 - 91,g.m_280206_() - gui.leftHeight,0);
            if (width <= 70) {
                g.m_280218_(ICONS,0,0,34,9,9,9);
                g.m_280168_().m_252880_(11,0,0);
            } else if (width > 81) {
                g.m_280168_().m_85841_(81f / width,1,1);
            }
            g.m_280056_(mc.f_91062_,label,0,0,0xffffff,true);
        } finally {
            g.m_280168_().m_85849_();
            RenderSystem.disableBlend();
        }
        gui.leftHeight += 10;
        event.setCanceled(true);
    }
}
