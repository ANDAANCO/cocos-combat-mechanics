package hexmedea.coco.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Interactive paper index. Item art, glint and page arrows use the active resource pack. */
class Tab extends Button {
    static final int INK=0xff3d3029, DIM=0xff655345, PAPER=0xfff8eccf, LINE=0x447b694b,
        BLUE=0xff225565, TEAL=0xff116056, VIOLET=0xff663f82, RED=0xffa1332d, GOLD=0xff834811;
    static final int NONE=0, SWORD=1, BOOK=2;
    static final ResourceLocation STOCK=ResourceLocation.fromNamespaceAndPath("coco_combat","textures/gui/paper.png");
    static final ResourceLocation PAGES=ResourceLocation.fromNamespaceAndPath("minecraft","textures/gui/book.png");
    private static final ItemStack[] ICONS={
        ItemStack.f_41583_,
        new ItemStack(Items.f_42388_), // diamond sword
        new ItemStack(Items.f_42614_), // book and quill
        new ItemStack(Items.f_42522_), // compass
        new ItemStack(Items.f_42383_), // iron sword
        new ItemStack(Items.f_151049_), // amethyst shard
        new ItemStack(Items.f_42690_), // enchanted book
        new ItemStack(Items.f_42747_), // totem
        new ItemStack(Items.f_42473_), // diamond chestplate
        new ItemStack(Items.f_151058_), // bundle
        new ItemStack(Items.f_42740_), // shield
        new ItemStack(Items.f_42612_), // bottle o' enchanting
        new ItemStack(Items.f_42524_), // clock
        new ItemStack(Items.f_42146_), // anvil
        new ItemStack(Items.f_42410_), // apple
        new ItemStack(Items.f_42436_)  // golden apple
    };
    private static final int[] CARDS={
        PAPER,0xff9cdbca,0xffffcd76,0xffffd379,0xfff4a68c,0xffcdb5ef,0xffa5cbe9,0xffffca7a,
        0xff93d5c3,0xffc4d991,0xffacc6ef,0xffbddc91,0xffffb78c,0xffa4d5d2
    };
    final String label;
    final int icon;
    boolean selected;

    Tab(int x,int y,int w,int h,String label,int icon,Runnable press) {
        super(x,y,w,h,Component.m_237113_(label),b -> press.run(),f_252438_);
        this.label=label;
        this.icon=icon;
    }

    static void box(GuiGraphics g,int x,int y,int w,int h,int color) {
        if (w>0 && h>0) g.m_280509_(x,y,x+w,y+h,color);
    }
    static void stock(GuiGraphics g,int x,int y,int w,int h) {
        for(int r=0;r<h;r+=256) for(int c=0;c<w;c+=256)
            g.m_280218_(STOCK,x+c,y+r,0,0,Math.min(w-c,256),Math.min(h-r,256));
    }
    static void crest(GuiGraphics g,int x,int y,int icon) {
        if (icon>0 && icon<ICONS.length) g.m_280203_(ICONS[icon],x,y);
    }
    // A card with clipped top corners and a flat tongue under the adjacent sheet.
    static void topTab(GuiGraphics g,int x,int y,int w,int h,int icon,boolean front,boolean hot) {
        int tint=icon==BOOK?0xffb96b36:0xff318575;
        box(g,x+3,y,w-6,1,INK);
        box(g,x+1,y+1,w-2,2,INK);
        box(g,x,y+3,w,h-3,INK);
        box(g,x+3,y+1,w-6,2,CARDS[icon]);
        box(g,x+2,y+2,w-4,1,CARDS[icon]);
        stock(g,x+1,y+3,w-2,h-3);
        if(!front) box(g,x+1,y+3,w-2,h-3,CARDS[icon]&0x00ffffff|0xda000000);
        box(g,x+3,y+1,w-6,2,tint);
        box(g,x+1,y+3,1,h-4,0x70ffffff);
        box(g,x+w-2,y+3,1,h-3,0x55542d1c);
        if(!front) box(g,x+1,y+h-2,w-2,2,0x38552c18);
        if(hot) box(g,x+1,y+3,w-2,h-3,0x50fffdeb);
    }

    void background(GuiGraphics g,int x,int y,int w,int h,boolean hot) {
        if (icon>=3) {
            int extra=selected?6:hot?4:0;
            x-=extra;
            w+=extra;
            box(g,x+2,y+2,w-1,h,0x5f402b20);
            box(g,x+2,y,w-2,h,0xff8a6543);
            box(g,x,y+2,w,h-4,0xff8a6543);
            box(g,x+1,y+1,w-1,h-2,0xff8a6543);
            int tint=CARDS[icon];
            box(g,x+2,y+1,w-2,h-2,tint);
            box(g,x+1,y+2,w-1,h-4,tint);
            box(g,x+2,y+1,w-2,1,0x70fffde8);
            box(g,x+2,y+h-2,w-2,1,0x38714425);
            if(selected || hot) {
                box(g,x+2,y+2,w-2,h-4,0x37fffde8);
                box(g,x+3,y+3,2,h-6,0xff7b5035);
            }
            box(g,x+w-4,y+1,4,h-2,0x23513624);
            box(g,x+w-1,y+1,1,h-2,0x4b513624);
        } else if (icon!=NONE) {
            int rise=selected?0:hot?1:3;
            topTab(g,x,y+rise,w,h-rise,icon,selected,hot);
        } else if (hot) {
            box(g,x+4,y+h-3,w-8,1,0xfff6c874);
        }
    }

    @Override protected void m_87963_(GuiGraphics g,int mx,int my,float partial) {
        int x=m_252754_(),y=m_252907_(),w=m_5711_(),h=m_93694_();
        boolean hot=f_93623_ && m_198029_();
        if (icon==NONE && ("<".equals(label) || ">".equals(label))) {
            if (f_93623_ || m_274382_())
                g.m_280218_(PAGES,x+(w-23)/2,y+(h-13)/2,hot?23:0,"<".equals(label)?205:192,23,13);
            else box(g,x+w/2-3,y+h/2,6,1,LINE);
            return;
        }
        background(g,x,y,w,h,hot);
        var font=Minecraft.m_91087_().f_91062_;
        boolean compact=icon!=NONE && w<48;
        int at=x+(w-font.m_92895_(label)-(icon==NONE?0:19))/2;
        if (icon>=3) {
            int extra=selected?6:hot?4:0;
            at=x-extra+(selected?2:hot?3:4);
        }
        int mid=y+h/2;
        if (icon>0 && icon<=BOOK && h>20 && !selected) mid+=hot?1:2;
        if (icon!=NONE) {
            crest(g,compact?x+(w-16)/2:at,mid-8,icon);
            at+=icon>=3 ? 17 : 19;
        }
        if (!compact) {
            int maxW = Math.max(8, x + w - at - 1);
            String shown = font.m_92895_(label) <= maxW ? label : font.m_92834_(label, Math.max(0, maxW - font.m_92895_("…"))) + "…";
            g.m_280056_(font,shown,at,mid-4,icon==NONE ? (hot?0xffffda8f:PAPER) : INK,false);
        }
    }
}
