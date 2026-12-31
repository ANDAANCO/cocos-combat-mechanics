package hexmedea.coco.pack;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import hexmedea.coco.forge.Compatibility;
import hexmedea.coco.forge.PlayerDefense;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Optional client HUD. The server never accepts ratings from clients. */
public final class Panel {
    private Panel() {}
    private static SimpleChannel channel;
    private static final Map<ServerPlayer,Reading> sent = new IdentityHashMap<>();

    public record Reading(int entity, double armor, double toughness) {
        public Reading {
            if (!Double.isFinite(armor) || !Double.isFinite(toughness))
                throw new IllegalArgumentException("non-finite armor rating");
        }

        public void write(FriendlyByteBuf buffer) {
            buffer.writeInt(entity);
            buffer.writeDouble(armor);
            buffer.writeDouble(toughness);
        }

        public static Reading read(FriendlyByteBuf buffer) {
            return new Reading(buffer.readInt(),buffer.readDouble(),buffer.readDouble());
        }

        private static String number(double value) {
            return BigDecimal.valueOf(value).setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        }
        public String armorValue() { return number(armor); }
        public String toughnessValue() { return number(toughness); }
        public String armorLabel() { return "甲 " + number(armor); }
        public String toughnessLabel() { return "韧 " + number(toughness); }
        public String hud() { return armorLabel() + "  " + toughnessLabel(); }
        public String description() { return "护甲 " + number(armor) + "   护甲韧性 " + number(toughness); }
    }

    // Only the client subscribes. This common packet handler has no client class references.
    public static final class Arrival extends Event {
        final Connection connection;
        final Reading reading;
        public Arrival(Connection connection, Reading reading) {
            this.connection = connection;
            this.reading = reading;
        }
    }

    public static Reading read(Player p) {
        if (Compatibility.armor()) return Armor.panel(p);
        double raw=PlayerDefense.raw(p,Attributes.f_22284_);
        return new Reading(p.m_19879_(),Compatibility.hostArmor() ? Math.max(0,raw) : raw,
            Math.max(0,PlayerDefense.raw(p,Attributes.f_22285_)));
    }

    public static void register() {
        var optional = NetworkRegistry.acceptMissingOr("1");
        channel = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath("coco_combat","armor"), () -> "1", optional, optional);
        channel.messageBuilder(Reading.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Reading::write).decoder(Reading::read)
            .consumerMainThread((reading,ctx) ->
                MinecraftForge.EVENT_BUS.post(new Arrival(ctx.get().getNetworkManager(),reading)))
            .add();

        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(Panel::commands);
        bus.addListener(Panel::tick);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> sent.remove(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> sent.remove(e.getEntity()));
        bus.addListener((PlayerEvent.Clone e) -> sent.remove(e.getOriginal()));
        bus.addListener((ServerStoppedEvent e) -> sent.clear());
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(LiteralArgumentBuilder.<CommandSourceStack>literal("cocoarmor")
            .requires(s -> Compatibility.PANEL && s.m_81373_() instanceof ServerPlayer)
            .executes(ctx -> {
                var source = ctx.getSource();
                var r = read(source.m_81375_());
                source.m_288197_(() -> Component.m_237110_("coco_combat.command.armor",r.armorValue(),r.toughnessValue()),false);
                return 1;
            }));
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (!Compatibility.PANEL || event.phase != TickEvent.Phase.END
            || !(event.player instanceof ServerPlayer p) || p.f_8906_ == null || p.f_19797_ % 5 != 0) return;
        Connection connection = p.f_8906_.f_9742_;
        if (!connection.m_129536_() || !channel.isRemotePresent(connection)) return;

        Reading reading;
        try {
            reading = read(p);
        } catch (IllegalArgumentException invalid) {
            sent.remove(p);
            return;
        }
        // Refresh after a missed initial packet or client-side level replacement.
        if (p.f_19797_ % 100 != 0 && reading.equals(sent.get(p))) return;
        channel.sendTo(reading,connection,NetworkDirection.PLAY_TO_CLIENT);
        sent.put(p,reading);
    }
}
