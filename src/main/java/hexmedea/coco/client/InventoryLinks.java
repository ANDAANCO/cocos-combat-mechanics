package hexmedea.coco.client;

import hexmedea.coco.forge.SheetSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="coco_combat",value=Dist.CLIENT)
public final class InventoryLinks {
    private InventoryLinks() {}

    @SubscribeEvent public static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen || event.getScreen() instanceof CreativeModeInventoryScreen)) return;
        var parent=(AbstractContainerScreen<?>) event.getScreen();
        event.addListener(new Link(parent,false));
        event.addListener(new Link(parent,true));
    }

    @SubscribeEvent public static void receive(SheetSync.Arrival packet) {
        var mc=Minecraft.m_91087_();
        if (mc.f_91080_ instanceof CocoScreen sheet && mc.m_91403_()!=null
                && mc.m_91403_().m_104910_()==packet.connection)
            sheet.accept(packet.response);
    }

    private static final class Link extends Tab {
        private final AbstractContainerScreen<?> parent;
        private final boolean guide;
        private boolean tooltip;
        Link(AbstractContainerScreen<?> parent, boolean guide) {
            super(0,0,62,18,I18n.m_118938_(guide ? "coco_combat.tab.guide":"coco_combat.tab.stats"),guide ? BOOK:SWORD,() -> {
                var mc=Minecraft.m_91087_();
                if (mc.f_91080_==parent && mc.f_91074_!=null)
                    ForgeHooksClient.pushGuiLayer(mc,new CocoScreen(mc.f_91074_,guide));
            });
            this.parent=parent;
            this.guide=guide;
            layout();
        }

        // The recipe book can move the inventory without calling init again.
        private void layout() {
            boolean creative=parent instanceof CreativeModeInventoryScreen;
            f_93624_=!creative || ((CreativeModeInventoryScreen)parent).m_258017_();
            int x=parent.getGuiLeft(), y=parent.getGuiTop();
            boolean side=creative || y<19;
            m_93674_(side ? 20:62);
            m_252865_(side ? Math.max(0,x-21) : x+(parent.getXSize()-124)/2+(guide ? 62:0));
            m_253211_(side ? y+4+(guide ? 19:0) : y-18);
            if (side && !tooltip) {
                m_257544_(Tooltip.m_257550_(Component.m_237115_(guide ? "coco_combat.tab.guide":"coco_combat.tab.stats")));
                tooltip=true;
            }
        }

        @Override void background(GuiGraphics g,int x,int y,int w,int h,boolean hot) {
            topTab(g,x,y,w,h,icon,false,hot);
        }

        @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial) {
            layout();
            super.m_88315_(g,mx,my,partial);
        }
    }
}
