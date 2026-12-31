package hexmedea.coco.forge;

import hexmedea.coco.Stats;
import hexmedea.coco.Stats.Points;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class PlayerStats {
    private PlayerStats() {}
    public interface ArmorInputs {
        double coco$accessoryArmor();
        void coco$accessoryArmor(double value);
        int coco$temporaryAgility();
        void coco$temporaryAgility(int value);
    }
    private static final DeferredRegister<Attribute> TYPES=DeferredRegister.create(ForgeRegistries.ATTRIBUTES,"coco_combat");
    private static RegistryObject<Attribute> pointsType(String key) {
        return TYPES.register(key,()->new RangedAttribute("attribute.coco_combat."+key,0,0,Integer.MAX_VALUE).m_22084_(true));
    }
    public static final RegistryObject<Attribute> STRENGTH=pointsType("strength"), AGILITY=pointsType("agility"),
        INTELLIGENCE=pointsType("intelligence");
    private static final List<RegistryObject<Attribute>> AXES=List.of(STRENGTH,AGILITY,INTELLIGENCE);
    private static final ResourceLocation MANA=iron("max_mana"), POWER=iron("spell_power"), RESIST=iron("spell_resist");
    private static ResourceLocation iron(String id) { return ResourceLocation.fromNamespaceAndPath("irons_spellbooks",id); }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeModificationEvent event)-> {
            for (var axis:AXES) event.add(EntityType.f_20532_,axis.get(),0);
        });
        var events=MinecraftForge.EVENT_BUS;
        events.addListener(EventPriority.HIGHEST,PlayerStats::clonePlayer);
        events.addListener(EventPriority.LOWEST,PlayerStats::finishReturn);
        events.addListener((TickEvent.PlayerTickEvent event)-> {
            if (event.phase==TickEvent.Phase.END && event.player instanceof ServerPlayer p) tick(p);
        });
        events.addListener((RegisterCommandsEvent event)->event.getDispatcher().register(
            net.minecraft.commands.Commands.m_82127_("cocostats").executes(ctx-> {
                var v=points(ctx.getSource().m_81375_());
                ctx.getSource().m_288197_(() -> Component.m_237110_("coco_combat.command.stats",
                    number(v.strength()),number(v.agility()),number(v.intelligence())),false);
                return 1;
            })));
    }
    private static String number(double n) { return java.math.BigDecimal.valueOf(n).stripTrailingZeros().toPlainString(); }

    private static boolean active() {
        return Compatibility.STATS;
    }
    public static void bind(Player p) {
        if (!STRENGTH.isPresent() || !p.m_9236_().f_46443_ && !active()) return;
        var str=p.m_21051_(STRENGTH.get());
        var agi=p.m_21051_(AGILITY.get());
        var intl=p.m_21051_(INTELLIGENCE.get());
        if (!p.m_9236_().f_46443_){
            // A client can connect to servers in different modes. Only an active server supplies this zero marker.
            for (var axis:AXES) {
                var src=p.m_21051_(axis.get());
                if (src!=null && src.m_22111_(StatLink.ENABLED)==null)
                    src.m_22118_(new AttributeModifier(StatLink.ENABLED,"coco_combat.active",0,AttributeModifier.Operation.ADDITION));
            }
        }
        link(p,Attributes.f_22276_,str,Stats.HEALTH);
        link(p,Attributes.f_22281_,str,Stats.ATTACK);
        link(p,Attributes.f_22284_,agi,Stats.ARMOR);
        link(p,Attributes.f_22283_,agi,Stats.SPEED);
        link(p,Attributes.f_22279_,agi,Stats.MOVE);
        link(p,ForgeRegistries.ATTRIBUTES.getValue(MANA),intl,Stats.MANA);
        link(p,ForgeRegistries.ATTRIBUTES.getValue(POWER),intl,Stats.POWER);
    }
    private static void link(Player p,Attribute target,AttributeInstance source,double scale) {
        if (target!=null && source!=null && p.m_21051_(target) instanceof StatLink out) out.coco$link(source,scale);
    }
    public static Points points(Player p) {
        return new Points(value(p,STRENGTH),value(p,AGILITY),value(p,INTELLIGENCE));
    }
    private static double value(Player p,RegistryObject<Attribute> key) {
        var attr=p.m_21051_(key.get());
        double n=attr==null ? 0 : attr.m_22135_();
        return Double.isFinite(n) && n>0 ? n : 0;
    }
    // Use a rating at the K10 boundary. Preserve native spell multipliers for their other consumers.
    public static double resistance(Player p) {
        var attr=ForgeRegistries.ATTRIBUTES.getValue(RESIST);
        double bonus=attr==null || p.m_21051_(attr)==null ? 0 : 100*(PlayerDefense.raw(p,attr)-1);
        double armor=p instanceof ServerPlayer && PlayerDefense.mode!=PlayerDefense.Mode.OFF
            ? Stats.armorResistance(MobResistance.armor(p)) : 0;
        return armor+bonus+StatLink.live(p.m_21051_(INTELLIGENCE.get()))*Stats.RESIST;
    }

    /** The caller owns its stable namespaced key. Updating a slot replaces all three axes in one operation. */
    public static void set(ServerPlayer player,ResourceLocation key,int str,int agi,int intl) {
        replace(player,key,new Points(str,agi,intl),false);
    }
    public static void setPersistent(ServerPlayer player,ResourceLocation key,int str,int agi,int intl) {
        replace(player,key,new Points(str,agi,intl),true);
    }
    public static void remove(ServerPlayer player,ResourceLocation key) {
        replace(player,key,Points.ZERO,false);
    }
    private static UUID id(ResourceLocation key) {
        return UUID.nameUUIDFromBytes(("coco_combat:points/"+java.util.Objects.requireNonNull(key)).getBytes(StandardCharsets.UTF_8));
    }
    public static Points source(Player player,ResourceLocation key) {
        UUID uuid=id(key);
        return new Points(amount(player,STRENGTH,uuid),amount(player,AGILITY,uuid),amount(player,INTELLIGENCE,uuid));
    }
    private static double amount(Player p,RegistryObject<Attribute> axis,UUID uuid) {
        var attr=p.m_21051_(axis.get());
        var mod=attr==null ? null : attr.m_22111_(uuid);
        return mod==null ? 0 : mod.m_22218_();
    }
    private static void replace(ServerPlayer p,ResourceLocation key,Points v,boolean persistent) {
        if (!p.m_20194_().m_18695_()) throw new IllegalStateException("server thread required");
        var before=points(p);
        UUID uuid=id(key);
        String name=(persistent ? "coco.saved/" : "coco.live/")+key;
        double[] values={v.strength(),v.agility(),v.intelligence()};
        for (int i=0;i<3;i++) {
            var axis=p.m_21051_(AXES.get(i).get());
            if (axis==null) continue;
            var old=axis.m_22111_(uuid);
            if (old!=null && old.m_22218_()==values[i] && name.equals(old.m_22214_())) continue;
            if (old!=null) axis.m_22120_(uuid);
            if (values[i]==0) continue;
            var mod=new AttributeModifier(uuid,name,values[i],AttributeModifier.Operation.ADDITION);
            if (persistent) axis.m_22125_(mod);
            else axis.m_22118_(mod);
        }
        reconcile(p,before,points(p));
    }
    // PlayerList assigns the old entity ID after Clone, changing the player's hash code.
    // Its AttributeMap stays with this instance and distinguishes successive lives.
    private static final Map<AttributeMap,Points> LAST=new WeakHashMap<>();
    private record ReturnHealth(float clipped,float original) {}
    private static final Map<AttributeMap,ReturnHealth> RETURNS=new WeakHashMap<>();
    private static void clonePlayer(PlayerEvent.Clone e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // restoreFrom sets health before Forge fires Clone. Only repair a cap-truncated transfer.
        float original=e.getOriginal().m_21223_();
        boolean clipped=!e.isWasDeath() && active() && Float.isFinite(original)
            && original>p.m_21223_() && p.m_21223_()==p.m_21233_();
        // Both clone paths retain bases and saved grants. Equipment rebuilds its own live grants.
        for (var axis:AXES) {
            var target=p.m_21051_(axis.get());
            var old=e.getOriginal().m_21051_(axis.get());
            if (old!=null && target!=null) target.m_22113_(old.m_22136_());
        }
        if (!clipped) return;
        p.m_21153_(Math.min(original,p.m_21233_()));
        if (original>p.m_21233_())
            RETURNS.put(p.m_21204_(),new ReturnHealth(p.m_21223_(),original));
    }
    private static void finishReturn(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || RETURNS.isEmpty()) return;
        // Give equipment its first update, then discard the remainder even if no source returned.
        var hp=RETURNS.remove(p.m_21204_());
        if (hp!=null && p.m_6084_() && p.m_21223_()==hp.clipped() && p.m_21233_()>hp.clipped())
            p.m_21153_(Math.min(hp.original(),p.m_21233_()));
    }

    private static void reconcile(ServerPlayer p,Points old,Points now) {
        if (!active()) return;
        // The accessory owner caches a multiplier based on live speed. Refresh on an axis change only.
        if (old.agility()!=now.agility() && Compatibility.coffer())
            hexmedea.coco.mixin.CofferMixin.coco$refresh(p);
        if (old.strength()>now.strength() && p.m_21223_()>p.m_21233_()) p.m_21153_(p.m_21233_());
        if (old.intelligence()>now.intelligence() && Compatibility.mana()) StatMana.clamp(p);
        if (now.equals(Points.ZERO)) LAST.remove(p.m_21204_()); else LAST.put(p.m_21204_(),now);
    }
    public static void tick(ServerPlayer p) {
        if (!active() || !p.m_6084_()) return;
        var old=LAST.getOrDefault(p.m_21204_(),Points.ZERO);
        var now=points(p);
        if (!old.equals(now)) reconcile(p,old,now);
        if (now.strength()>0 && p.f_19797_>0 && p.f_19797_%20==0 && p.m_21223_()<p.m_21233_())
            p.m_5634_((float)(Stats.REGEN*now.strength()));
    }
}
