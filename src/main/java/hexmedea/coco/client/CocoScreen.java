package hexmedea.coco.client;

import static hexmedea.coco.Sheet.number;
import static hexmedea.coco.client.Tab.*;
import hexmedea.coco.client.Guide.Topic;
import hexmedea.coco.Sheet;
import hexmedea.coco.forge.SheetSync;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.registries.ForgeRegistries;

final class CocoScreen extends Screen {
    private static final String[] STAT_KEYS={"overview","combat","spell","school","accessory","gear","other"};
    private static final int[] STAT_ICONS={3,4,5,6,7,8,9};
    private static final int[] HITS={5,10,20,40,80,100,200,500,1000,2000,5000};
    private static int sequence;

    private final LocalPlayer owner;
    private final int token=++sequence;
    private int ticks, received=-100, hit=5, topic, section, offset;
    private boolean guide;
    private Sheet sheet;
    private List<Catalog.Row> rows=List.of();
    private int left,top,w,h,x,y,width,height,capacity;
    private Tab previous,next;
    private String tooltip;

    private static String tr(String key, Object... args) {
        return I18n.m_118938_(key, args);
    }

    CocoScreen(LocalPlayer player, boolean guide) {
        super(Component.m_237115_("coco_combat.title"));
        this.owner=player;
        this.guide=guide;
    }

    @Override protected void m_7856_() {
        w=Math.min(406,f_96543_-12);
        h=Math.min(270,f_96544_-14);
        left=(f_96543_-w)/2;
        top=(f_96544_-h)/2;
        x=left+90;
        y=top+39;
        width=w-109;
        height=h-69;
        capacity=Math.max(1,(height-30)/17)*2;
        controls();
        if (sheet==null) refresh();
    }

    private void refresh() {
        var conn=f_96541_.m_91403_();
        if (conn==null || f_96541_.f_91074_!=owner || !conn.m_104910_().m_129536_()) return;
        if (!SheetSync.request(conn.m_104910_(),token)) {
            try { update(SheetSync.capture(owner)); }
            catch (IllegalArgumentException | ArithmeticException invalid) { update(null); }
        }
    }

    @Override public void m_86600_() {
        if (f_96541_.f_91074_!=owner || !owner.m_6084_()) {
            m_7379_();
            return;
        }
        if (++ticks%10==0) refresh();
        if (sheet!=null && ticks-received>50) update(null);
    }

    void accept(SheetSync.Response response) {
        if (token==response.token() && f_96541_.f_91074_==owner && response.sheet().entity()==owner.m_19879_())
            update(response.sheet());
    }

    private void update(Sheet value) {
        received=ticks;
        if (value!=null && value.equals(sheet)) return;
        boolean layout=!guide && Catalog.sections(value)!=Catalog.sections(sheet);
        sheet=value;
        if (layout) {
            if ((Catalog.sections(value)&(1<<section))==0) section=offset=0;
            controls();
        } else collect();
    }

    private static String translated(String id) {
        var key=ResourceLocation.m_135820_(id);
        var attr=key==null ? null : ForgeRegistries.ATTRIBUTES.getValue(key);
        if (attr==null) return id;
        var name=Component.m_237115_(attr.m_22087_()).getString();
        return name.equals(attr.m_22087_()) ? key.m_135815_() : name;
    }

    private int pages() { return Math.max(1,(rows.size()+capacity-1)/capacity); }
    private void collect() {
        rows=sheet==null || guide || section==0 || section==Catalog.GEAR
            ? List.of() : Catalog.rows(sheet,section,CocoScreen::translated,(key,def)->I18n.m_118936_(key)?tr(key):def);
        offset=Math.min(offset,pages()-1);
        if (previous!=null) {
            previous.f_93624_=next.f_93624_=pages()>1;
            previous.f_93623_=offset>0;
            next.f_93623_=offset+1<pages();
        }
    }

    private Tab button(int xx,int yy,int ww,int hh,String name,int icon,boolean selected,Runnable action) {
        var tab=new Tab(xx,yy,ww,hh,name,icon,action);
        tab.selected=selected;
        return m_142416_(tab);
    }

    private void switchTo(boolean help,int page) {
        guide=help;
        if (help) topic=page;
        else section=page;
        offset=0;
        controls();
    }

    private int hitY() { return y+(height-21)/2; }
    private void controls() {
        m_169413_();
        previous=next=null;
        int tabs=left+82;
        button(tabs,top+2,76,25,tr("coco_combat.tab.stats"),SWORD,!guide,()->switchTo(false,section));
        button(tabs+78,top+2,76,25,tr("coco_combat.tab.guide"),BOOK,guide,()->switchTo(true,topic));
        button(left+w-66,top+8,56,17,tr("coco_combat.button.back"),NONE,false,this::m_7379_);
        int count=guide ? Guide.TOPICS.length : STAT_KEYS.length;
        int mask=guide ? (1<<count)-1 : Catalog.sections(sheet);
        int pitch=Math.min(33,(height+13)/Integer.bitCount(mask)), row=0;
        for (int i=0;i<count;i++) {
            if ((mask&(1<<i))==0) continue;
            int index=i;
            String label=guide ? tr(Guide.topicKey(i)) : tr("coco_combat.section."+STAT_KEYS[i]);
            int icon=guide ? Guide.TOPICS[i].icon() : STAT_ICONS[i];
            button(left+6,y-3+row++*pitch,63,pitch-3,label,icon,
                i==(guide?topic:section),()->switchTo(guide,index));
        }
        if (!guide && section==0) {
            button(x+width-93,hitY(),23,18,"<",NONE,false,()->cycle(-1));
            button(x+width-23,hitY(),23,18,">",NONE,false,()->cycle(1));
        } else if (!guide && section!=Catalog.GEAR) {
            previous=button(x+width-78,y,23,16,"<",NONE,false,()->turn(-1));
            next=button(x+width-23,y,23,16,">",NONE,false,()->turn(1));
        }
        collect();
    }

    private void cycle(int delta) { hit=Math.floorMod(hit+delta,HITS.length); }
    private void turn(int delta) {
        offset=Math.max(0,Math.min(pages()-1,offset+delta));
        collect();
    }

    @Override public boolean m_6050_(double mx,double my,double delta) {
        if (delta==0) return false;
        int d=delta<0 ? 1:-1;
        if (guide) switchTo(true,Math.floorMod(topic+d,Guide.TOPICS.length));
        else if (section==0) cycle(d);
        else turn(d);
        return true;
    }

    @Override public boolean m_7933_(int key,int scan,int mods) {
        if (f_96541_.f_91066_.f_92092_.m_90832_(key,scan)) { m_7379_(); return true; }
        return super.m_7933_(key,scan,mods);
    }

    @Override public void m_7379_() { ForgeHooksClient.popGuiLayer(f_96541_); }
    @Override public boolean m_7043_() { return false; }

    private int size(String s) { return f_96547_.m_92895_(s); }
    private void text(GuiGraphics g,String s,int xx,int yy,int color) {
        g.m_280056_(f_96547_,s,xx,yy,color,false);
    }
    private void right(GuiGraphics g,String s,int xx,int yy,int color) { text(g,s,xx-size(s),yy,color); }
    private void center(GuiGraphics g,String s,int xx,int yy,int color) { text(g,s,xx-size(s)/2,yy,color); }
    private String fit(String s,int space) {
        return size(s)<=space ? s : f_96547_.m_92834_(s,Math.max(0,space-size("…")))+"…";
    }

    private String status() {
        if (sheet==null) return tr(ticks<50 ? "coco_combat.status.loading":"coco_combat.status.waiting");
        return switch (sheet.mode()) {
            case PACK -> tr("coco_combat.status.pack");
            case VANILLA -> tr("coco_combat.status.vanilla");
            case SHADOW -> tr("coco_combat.status.shadow");
            case OFF -> tr("coco_combat.status.off");
            case LOCAL -> tr("coco_combat.status.local");
        };
    }

    private static void cut(GuiGraphics g,int x,int y,int w,int h,int tint) {
        box(g,x+3,y,w-6,h,tint);
        box(g,x+1,y+1,w-2,h-2,tint);
        box(g,x,y+3,w,h-6,tint);
    }

    // The shadow widens where the corner lifts away from the lower sheet.
    private static void fold(GuiGraphics g,int right,int bottom,int n,int face,int back) {
        for (int i=0;i<n;i++) {
            box(g,right-i-2,bottom-n+i,i+2,1,back);
            box(g,right-n,bottom-n+i,n-i,1,face);
            box(g,right-n-1,bottom-n+i,1,1,0xffc69860);
        }
        box(g,right-n,bottom-n-1,n,1,0xffc69860);
        box(g,right-n+1,bottom-n+1,n-3,1,0xaffffade);
        box(g,right-n+1,bottom-n+2,1,n-4,0xaffffade);
    }

    // A short, ragged edge on a strip of dyed paper.
    private static void strip(GuiGraphics g,int x,int y,int w,int h,int tint) {
        box(g,x+2,y,w-4,h,tint);
        box(g,x,y+2,2,h-3,tint);
        box(g,x+w-2,y+1,2,h-3,tint);
        box(g,x+4,y+h,w-10,1,0x245e3418);
    }

    private void frame(GuiGraphics g) {
        box(g,0,0,f_96543_,f_96544_,0x94151621);
        int a=left+4,b=top+6,r=left+w,d=top+h;
        // Linen cover, two exposed endpapers, and the narrow gutter.
        cut(g,a+3,b+4,w-4,h-6,0x720e0b10);
        cut(g,a,b,w-4,h-6,0xff271f1a);
        cut(g,a+1,b+1,w-6,h-8,0xff133c3b);
        cut(g,a+2,b+2,w-9,h-11,0xff305e59);
        box(g,a+3,b+2,w-11,1,0xff50807a);
        box(g,a+2,b+4,1,h-15,0xff57847c);
        box(g,a+4,b+21,58,h-38,0xff234b48);
        for (int j=a+8;j<r-8;j+=6) box(g,j,d-6,3,1,0xff83917a);
        for (int j=b+7;j<d-10;j+=6) box(g,a+5,j,1,3,0xff879682);
        for (int j=b+6;j<d-10;j+=6) box(g,r-5,j,1,3,0xff879682);
        int px=left+72,py=top+26,pw=r-10-px,ph=d-13-py;
        cut(g,px-6,py+1,pw+9,ph+5,0xff192e28);
        cut(g,px-6,py+1,pw+8,ph+4,0xffa8794f);
        cut(g,px-5,py,pw+7,ph+4,0xffeed4a0);
        cut(g,px-3,py+2,pw+5,ph+1,0xffae8b5d);
        cut(g,px-3,py+1,pw+4,ph+1,0xffffe4af);
        cut(g,px-2,py,pw+2,ph+1,0xffb38860);
        stock(g,px,py,pw,ph);
        box(g,px,py,pw,1,0xfffff5da);
        box(g,px,py,2,ph,0x60683e24);
        box(g,px+2,py,3,ph,0x2b815c37);
        box(g,px+5,py,5,ph,0x107f4d28);
        box(g,px+14,py,1,ph,0x63c36655);
        box(g,px+pw-1,py,1,ph,0x50a77545);
        box(g,px,py+ph-1,pw,1,0x44a77545);
        fold(g,px+pw,py+ph,12,0xffeed29d,0xffceb17f);
        text(g,fit(tr("coco_combat.title.short"),66),left+11,top+13,0xffffebbc);
        String state=status();
        int footer=top+h-25;
        box(g,x,footer-4,width,1,0x7199724e);
        text(g,fit(state,width-4),x,footer,sheet!=null && sheet.mode()==Sheet.Mode.PACK?TEAL:GOLD);
        String hint=guide ? tr("coco_combat.hint.guide") : section==0 ? tr("coco_combat.hint.overview") :
            section==Catalog.GEAR ? tr("coco_combat.hint.gear") : tr("coco_combat.hint.hover");
        if (size(hint)+size(state)+11<width) right(g,hint,x+width-4,footer,DIM);
    }

    private void binding(GuiGraphics g) {
        int l=left+60,span=h-91;
        for(int i=0;i<4;i++) {
            int yy=top+56+i*span/3;
            box(g,l+17,yy-2,6,7,0xffcca671);
            box(g,l+18,yy-1,4,5,0xff594133);
            box(g,l+5,yy+3,15,2,0x3b482414);
            box(g,l+5,yy-1,16,5,0xff4a3422);
            box(g,l+4,yy,18,3,0xff69462b);
            box(g,l+5,yy,16,2,0xffdaa65f);
            box(g,l+7,yy-1,10,1,0xfff7cb80);
            box(g,l+8,yy,6,1,0xffffefba);
            box(g,l+16,yy+1,4,1,0xffb97a3c);
        }
    }

    @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial) {
        tooltip=null;
        frame(g);
        if (guide) guide(g);
        else if (sheet==null) center(g,status(),x+width/2,y+height/2,DIM);
        else if (section==0) overview(g);
        else if (section==Catalog.GEAR) gear(g);
        else attributes(g,mx,my);
        super.m_88315_(g,mx,my,partial);
        binding(g);
        if (tooltip!=null) {
            int max=Math.max(80,Math.max(mx,f_96543_-mx)-24);
            g.m_280245_(f_96547_,f_96547_.m_92923_(Component.m_237113_(tooltip),max),mx,my);
        }
    }

    private void overview(GuiGraphics g) {
        int half=width/2, sy=hitY(), step=(sy-y-20)/4;
        String hp=number(sheet.get("health"))+" / "+number(sheet.get("minecraft:generic.max_health"));
        crest(g,x-2,y-3,14);
        crest(g,x+half+4,y-3,15);
        pair(g,0,y+1,tr("coco_combat.overview.health"),hp,RED,15);
        pair(g,1,y+1,tr("coco_combat.overview.absorption"),number(sheet.get("absorption")),GOLD,15);
        box(g,x,y+14,width,2,0xffd8c49f);
        double part=sheet.get("health")/Math.max(.001,sheet.get("minecraft:generic.max_health"));
        int filled=(int)(width*Math.max(0,Math.min(1,part)));
        box(g,x,y+14,filled,2,0xffbd5741);
        box(g,x+1,y+13,filled-3,1,0xffdd7d5c);
        int axesY=y+18+(step-8)/2;
        axis(g,0,axesY,tr("coco_combat.axis.str"),"strength",RED);
        axis(g,1,axesY,tr("coco_combat.axis.agi"),"agility",TEAL);
        axis(g,2,axesY,tr("coco_combat.axis.int"),"intelligence",VIOLET);
        int yy=axesY+step;
        pair(g,0,yy,tr(sheet.get("netArmor")>0 ? "coco_combat.overview.net_armor":"coco_combat.overview.raw_armor"),number(sheet.get("armor")),TEAL,0);
        pair(g,1,yy,tr("coco_combat.overview.magic_resist"),number(sheet.get("resist")),VIOLET,0);
        pair(g,0,yy+step,tr("coco_combat.overview.toughness"),number(sheet.get("toughness")),TEAL,0);
        pair(g,0,yy+2*step,tr("coco_combat.overview.resistance"),tr("coco_combat.unit.level",number(sheet.get("resistance"))),INK,0);
        if (sheet.values().containsKey("irons_spellbooks:spell_resist") || sheet.get("oak")>0) {
            pair(g,1,yy+step,tr("coco_combat.overview.prot_both"),number(sheet.get("protection"))+" / "+number(sheet.get("spellProtection")),VIOLET,0);
            pair(g,1,yy+2*step,tr("coco_combat.overview.oak"),tr("coco_combat.unit.level",number(sheet.get("oak"))),INK,0);
        } else {
            pair(g,1,yy+step,tr("coco_combat.overview.prot_phys"),number(sheet.get("protection")),TEAL,0);
            pair(g,1,yy+2*step,tr("coco_combat.overview.prot_magic"),number(sheet.get("spellProtection")),VIOLET,0);
        }
        box(g,x,sy-3,width,1,0xffa4855c);
        box(g,x,sy-1,width,1,LINE);
        String hitTitle=tr("coco_combat.overview.preview");
        text(g,hitTitle,x+2,sy+6,INK);
        if (width>246 && size(hitTitle)+size(tr("coco_combat.overview.scroll"))+104<width)
            right(g,tr("coco_combat.overview.scroll"),x+width-100,sy+6,DIM);
        center(g,tr("coco_combat.unit.hit",HITS[hit]),x+width-46,sy+6,RED);
        try {
            int t=sy+21, col=(width-53)/2, start=x+width-2*col;
            int pitch=(y+height-t-17)/3;
            box(g,x,t+17,width,1,0x557d613a);
            text(g,tr("coco_combat.overview.result"),x+6,t+5,DIM);
            String[] keys={tr("coco_combat.overview.taken"),tr("coco_combat.overview.mitigated"),tr("coco_combat.overview.ehp")};
            for (int k=0;k<3;k++) {
                int ty=t+17+k*pitch;
                if (k>0) box(g,x,ty,width,1,LINE);
                text(g,keys[k],x+6,ty+(pitch-8)/2,DIM);
            }
            for (int i=0;i<2;i++) {
                boolean magic=i==1;
                var result=sheet.hit(HITS[hit],magic);
                int l=start+col*i, mid=l+col/2, tint=magic ? VIOLET:TEAL;
                strip(g,mid-32,t+2,64,13,magic?0xffe3d2e6:0xffbfdfc6);
                crest(g,mid-22,t+1,magic?5:4);
                text(g,tr(magic?"coco_combat.channel.magic":"coco_combat.channel.physical"),mid-4,t+5,tint);
                String[] values={
                    number(result.damage()),
                    Sheet.reduction(result,tr("coco_combat.unit.left_prefix")),
                    tr("coco_combat.unit.multiplier",number(result.effectiveLife()))
                };
                for (int k=0;k<3;k++) {
                    int ty=t+17+k*pitch+(pitch-8)/2;
                    center(g,values[k],mid,ty,k==0 ? INK : k==1 && result.effectiveLife()<1 ? RED:tint);
                }
            }
        } catch (ArithmeticException | IllegalArgumentException unsupported) {
            center(g,tr("coco_combat.overview.out_of_range"),x+half,sy+35,DIM);
        }
    }

    private void axis(GuiGraphics g,int col,int yy,String label,String key,int tint) {
        int l=x+width*col/3, r=x+width*(col+1)/3;
        if (col>0) box(g,l,yy-1,1,10,LINE);
        String id="coco_combat:"+key;
        String value=sheet.values().containsKey(id) ? number(sheet.get(id)) : "—";
        int gap=5, available=r-l-size(label)-gap-6;
        value=fit(value,available);
        int start=l+(r-l-size(label)-gap-size(value))/2;
        text(g,label,start,yy,DIM);
        text(g,value,start+size(label)+gap,yy,tint);
    }

    private void pair(GuiGraphics g,int col,int yy,String key,String value,int tint,int indent) {
        int l=x+col*(width/2+6), edge=l+width/2-6;
        text(g,fit(key,edge-l-size(value)-indent-2),l+indent,yy,DIM);
        right(g,value,edge,yy,tint);
    }

    private void attributes(GuiGraphics g,int mx,int my) {
        String title=tr("coco_combat.section_title."+STAT_KEYS[section]);
        strip(g,x-1,y+1,size(title)+11,14,0xfff2d082);
        text(g,title,x+4,y+4,INK);
        if (pages()>1) center(g,(offset+1)+"/"+pages(),x+width-39,y+4,INK);
        int end=Math.min(rows.size()-offset*capacity,capacity);
        int pitch=Math.min(24,(height-30)/Math.max(1,(end+1)/2)), cw=width/2-5;
        for (int i=0;i<end;i++) {
            var row=rows.get(offset*capacity+i);
            int l=x+(width/2+5)*(i%2),t=y+18+(i/2)*pitch;
            boolean hover=mx>=l && mx<l+cw && my>=t && my<t+pitch;
            if (hover) box(g,l,t,cw,pitch,0xffefd499);
            box(g,l,t,cw,1,LINE);
            int ty=t+(pitch-8)/2;
            text(g,fit(row.name(),cw-size(row.text())-10),l+3,ty,INK);
            right(g,row.text(),l+cw-3,ty,row.id().endsWith("_magic_resist") ? VIOLET:TEAL);
            if (hover) tooltip=row.name()+"  "+row.text()+"\n"+tr("coco_combat.tooltip.raw",number(sheet.get(row.id())))+"\n"+row.id();
        }
        String note=switch(section) {
            case Catalog.COMBAT -> tr("coco_combat.note.combat");
            case Catalog.SCHOOL -> tr("coco_combat.note.school");
            case Catalog.SPELL -> tr("coco_combat.note.spell");
            case Catalog.ACCESSORY -> tr("coco_combat.note.accessory");
            default -> tr("coco_combat.note.other");
        };
        text(g,fit(note,width),x,y+height-8,DIM);
    }

    private void gear(GuiGraphics g) {
        box(g,x,y+17,width,1,0xffa4855c);
        box(g,x,y+19,width,1,LINE);
        text(g,tr("coco_combat.gear.slot"),x+5,y+5,BLUE);
        center(g,tr("coco_combat.gear.durability"),x+width/2,y+5,BLUE);
        right(g,tr("coco_combat.gear.saves"),x+width-6,y+5,BLUE);
        String[] slots={tr("coco_combat.slot.feet"),tr("coco_combat.slot.legs"),tr("coco_combat.slot.chest"),tr("coco_combat.slot.head")};
        int pitch=(height-42)/4;
        for (int i=0;i<4;i++) {
            int k=3-i,t=y+20+i*pitch;
            double max=sheet.get("max"+k),rem=sheet.get("left"+k);
            int ty=t+(pitch-11)/2;
            text(g,slots[k],x+5,ty,INK);
            center(g,max==0 ? "—" : number(rem)+" / "+number(max),x+width/2,ty,rem<=1&&max>0 ? RED:INK);
            box(g,x,t+pitch-4,width,1,LINE);
            if (max>0) {
                box(g,x,t+pitch-5,width,3,0xffd5c4a5);
                box(g,x,t+pitch-5,(int)Math.max(0,Math.min(width,width*rem/max)),3,rem/max<.2?RED:0xff398777);
            }
            String key="guard"+k;
            right(g,sheet.values().containsKey(key) ? number(sheet.get(key))+" / 3":"—",x+width-6,ty,
                sheet.values().containsKey(key) && sheet.get(key)==0 ? RED:TEAL);
        }
        text(g,fit(tr(sheet.get("guard")>0 ? "coco_combat.gear.note_on":"coco_combat.gear.note_off"),width),x,y+height-12,DIM);
    }

    private void guide(GuiGraphics g) {
        String[] copy=Guide.page(topic,sheet,(key,args)->I18n.m_118938_(key,args));
        strip(g,x-1,y-1,size(copy[0])+13,15,0xfff2cd7a);
        text(g,fit(copy[0],width-42),x+5,y+3,INK);
        right(g,(topic+1)+" / "+Guide.TOPICS.length,x+width-2,y+3,DIM);
        box(g,x,y+17,width,1,0x8b8f6746);
        int lineCount=0;
        for (int i=1; i<copy.length; i++) lineCount+=f_96547_.m_92923_(Component.m_237113_(copy[i]),width-18).size();
        int dy=Math.max(9,Math.min(18,(height-48)/Math.max(1,lineCount)));
        int t=y+24;
        for (int i=1;i<copy.length;i++) {
            var lines=f_96547_.m_92923_(Component.m_237113_(copy[i]),width-18);
            if (i==3) {
                int high=lines.size()*dy+7,base=t-4;
                // A loose note, attached near its top edge, with a lifted right corner.
                box(g,x+2,base+2,width-3,high,0x33633a1d);
                box(g,x+4,base+high+2,width-18,1,0x19532f13);
                box(g,x,base,width-2,high,0xffffe49b);
                box(g,x+1,base,width-4,1,0xfffff7c4);
                box(g,x,base+high-1,width-3,1,0xffd3a95e);
                fold(g,x+width-2,base+high,8,0xffffcb72,0xffebd6a9);
                int tx=x+width/2-18;
                for(int r=0;r<3;r++) {
                    int shift=r==1?1:0;
                    box(g,tx+shift,base-4+2*r,36-shift,2,0xb7a1cabb);
                }
            }
            for (var line:lines) {
                if(i<3) box(g,x+2,t+10,width-4,1,0x3565756c);
                g.m_280649_(f_96547_,line,x+6,t,i==3?0xff593510:INK,false);
                t+=dy;
            }
            t+=7;
        }
    }
}
