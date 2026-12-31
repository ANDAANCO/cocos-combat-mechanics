package hexmedea.coco.forge;

import hexmedea.coco.Sheet;
import hexmedea.coco.pack.Panel;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.ForgeRegistries;

/** Optional, on-demand, owner-only snapshot. No game state is supplied by the request. */
public final class SheetSync {
    private SheetSync() {}
    private static final int LIMIT = 512;
    private static final ResourceLocation OAK = ResourceLocation.fromNamespaceAndPath("irons_spellbooks","oakskin");
    private static final ResourceLocation RESIST = ResourceLocation.fromNamespaceAndPath("irons_spellbooks","spell_resist");
    // A respawn reuses the entity ID (equals/hashCode) but resets tickCount.
    // Scope the throttle to the new player instance, just like the attribute restore.
    private static final Map<net.minecraft.world.entity.ai.attributes.AttributeMap,Integer> last = new WeakHashMap<>();
    private static SimpleChannel channel;
    private record Request(int token) {}
    public record Response(int token, Sheet sheet) {
        public void write(FriendlyByteBuf buf) {
            buf.writeInt(token);
            buf.writeInt(sheet.entity());
            buf.m_130070_(sheet.mode().name());
            buf.m_130130_(sheet.values().size());
            sheet.values().forEach((key, value) -> {
                buf.m_130072_(key,256);
                buf.writeDouble(value);
            });
        }

        public static Response read(FriendlyByteBuf buf) {
            int token = buf.readInt();
            int entity = buf.readInt();
            var mode = Sheet.Mode.valueOf(buf.m_130136_(12));
            int size = buf.m_130242_();
            if (size < 0 || size > LIMIT) throw new IllegalArgumentException("Invalid combat sheet size");
            var values = new HashMap<String,Double>();
            for (int i = 0; i < size; i++) values.put(buf.m_130136_(256), buf.readDouble());
            return new Response(token, new Sheet(entity, mode, values));
        }
    }
    public static final class Arrival extends Event {
        public final Connection connection;
        public final Response response;
        Arrival(Connection connection, Response response) {
            this.connection = connection;
            this.response = response;
        }
    }

    public static void register() {
        var optional = NetworkRegistry.acceptMissingOr("1");
        channel = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath("coco_combat","sheet"), () -> "1", optional, optional);
        channel.messageBuilder(Request.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((q,b) -> b.writeInt(q.token)).decoder(b -> new Request(b.readInt()))
            .consumerMainThread((q,ctx) -> {
                ServerPlayer player = ctx.get().getSender();
                if (player == null || !player.m_6084_()) return;
                var connection = ctx.get().getNetworkManager();
                if (player.f_8906_ == null || player.f_8906_.f_9742_ != connection
                        || !channel.isRemotePresent(connection)) return;
                var identity=player.m_21204_();
                Integer prior = last.get(identity);
                if (prior != null && player.f_19797_ - prior < 5) return;
                last.put(identity, player.f_19797_);
                try {
                    var sheet = capture(player);
                    channel.sendTo(new Response(q.token,sheet),connection,NetworkDirection.PLAY_TO_CLIENT);
                } catch (IllegalArgumentException | ArithmeticException invalid) {
                    // An invalid rating must not replace a valid reading or affect combat.
                }
            }).add();
        channel.messageBuilder(Response.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Response::write).decoder(Response::read)
            .consumerMainThread((r,ctx) ->
                MinecraftForge.EVENT_BUS.post(new Arrival(ctx.get().getNetworkManager(),r))).add();
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> last.clear());
    }

    public static boolean request(Connection connection, int token) {
        if (!channel.isRemotePresent(connection)) return false;
        channel.sendTo(new Request(token),connection,NetworkDirection.PLAY_TO_SERVER);
        return true;
    }

    private static double level(Player p, MobEffect effect) {
        var active = effect == null ? null : p.m_21124_(effect);
        return active == null ? 0 : active.m_19564_()+1d;
    }

    public static Sheet capture(Player p) {
        var mode = p instanceof ServerPlayer ? Sheet.Mode.valueOf(PlayerDefense.mode.name()) : Sheet.Mode.LOCAL;
        var v = new HashMap<String,Double>();
        v.put("health", (double)p.m_21223_());
        v.put("absorption", (double)p.m_6103_());
        if (mode != Sheet.Mode.LOCAL && Compatibility.PANEL) {
            var reading = Panel.read(p);
            v.put("netArmor",1d);
            v.put("armor",reading.armor());
            v.put("toughness",reading.toughness());
        } else {
            v.put("armor",PlayerDefense.raw(p,Attributes.f_22284_));
            v.put("toughness",Math.max(0,PlayerDefense.raw(p,Attributes.f_22285_)));
        }
        if (mode == Sheet.Mode.PACK || mode == Sheet.Mode.VANILLA) v.put("wear",ArmorWear.rate());
        v.put("resist",PlayerStats.resistance(p));
        var pts=PlayerStats.points(p);
        v.put("coco_combat:strength",pts.strength());
        v.put("coco_combat:agility",pts.agility());
        v.put("coco_combat:intelligence",pts.intelligence());
        v.put("resistance",level(p,MobEffects.f_19606_));
        var oak=Compatibility.oak() ? ForgeRegistries.MOB_EFFECTS.getValue(OAK) : null;
        v.put("oak",oak instanceof PlayerDefense.OakFallback ? level(p,oak) : 0d);
        var sources = p.m_269291_();
        v.put("protection",Math.max(0d,EnchantmentHelper.m_44856_(p.m_6168_(),sources.m_269075_(p))));
        v.put("spellProtection",Math.max(0d,EnchantmentHelper.m_44856_(p.m_6168_(),sources.m_269425_())));
        boolean guard=mode!=Sheet.Mode.LOCAL && Compatibility.GUARD;
        if (guard) v.put("guard",1d);
        var worn = ArmorWear.snapshot(p);
        for (int i=0; i<worn.length; i++) {
            var item = worn[i];
            if (!item.m_41763_()) continue;
            v.put("left"+i,(double)(item.m_41776_()-item.m_41773_()));
            v.put("max"+i,(double)item.m_41776_());
            if (guard && item.m_41720_() instanceof net.minecraft.world.item.ArmorItem)
                v.put("guard"+i,(double)ArmorWear.remainingGuards(item));
        }
        var attrs = p.m_21204_();
        var resist = ForgeRegistries.ATTRIBUTES.getValue(RESIST);
        for (var entry : ForgeRegistries.ATTRIBUTES.getEntries()) {
            if (v.size() >= LIMIT) break;
            var attr = entry.getValue();
            if (!attrs.m_22171_(attr) || (mode == Sheet.Mode.LOCAL && !attr.m_22086_())) continue;
            String key = entry.getKey().m_135782_().toString();
            double n = attr==resist ? 1+v.get("resist")/100
                : key.endsWith("_magic_resist") ? PlayerDefense.raw(p,attr) : attrs.m_22181_(attr);
            if (Double.isFinite(n) && key.length() <= 256) v.put(key,n);
        }
        // Derive depth from the signed target-side reading. Native armor can already be clamped.
        if (v.containsKey("netArmor") && Compatibility.armor())
            v.replace("aghanim_accessories:negative_armor",Math.max(0,-v.get("armor")));
        return new Sheet(p.m_19879_(),mode,v);
    }
}
