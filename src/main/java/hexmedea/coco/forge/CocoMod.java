package hexmedea.coco.forge;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import hexmedea.coco.Calculate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.common.Mod;

@Mod("coco_combat")
public final class CocoMod {
    public CocoMod(net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext context) {
        hexmedea.coco.pack.Panel.register();
        PlayerStats.register(context.getModEventBus());
        SheetSync.register();
        if (Compatibility.maidMeals()) hexmedea.coco.compat.MaidMeals.register();
        if (Compatibility.pack()) hexmedea.coco.pack.LedgerStore.register();
        MinecraftForge.EVENT_BUS.addListener(this::start);
        MinecraftForge.EVENT_BUS.addListener(this::stop);
        MinecraftForge.EVENT_BUS.addListener(this::commands);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST,this::observe);
    }
    private void start(ServerStartingEvent event) {
        PlayerDefense.mode = Compatibility.active()
            ? (Compatibility.pack() ? PlayerDefense.Mode.PACK : PlayerDefense.Mode.VANILLA)
            : ("shadow".equals(Compatibility.REQUEST) ? PlayerDefense.Mode.SHADOW : PlayerDefense.Mode.OFF);
        System.out.println("COCO_MODE "+PlayerDefense.mode+" requested="+Compatibility.REQUEST+" "+Compatibility.status());
    }
    private void observe(LivingHurtEvent hit) {
        if (PlayerDefense.mode == PlayerDefense.Mode.SHADOW && hit.getEntity() instanceof Player player)
            PlayerDefense.observe(player, hit.getSource(), hit.getAmount());
    }
    private void stop(ServerStoppedEvent event) { PlayerDefense.mode = PlayerDefense.Mode.OFF; }

    private void commands(RegisterCommandsEvent event) {
        var command = LiteralArgumentBuilder.<CommandSourceStack>literal("coco")
            .requires(source -> source.m_6761_(2))
            .executes(ctx -> send(ctx.getSource(),PlayerDefense.mode+" "+Compatibility.status()+" | /coco "+Calculate.USAGE,1))
            .then(RequiredArgumentBuilder.<CommandSourceStack,String>argument("input",StringArgumentType.greedyString())
                .executes(ctx -> {
                    String input = StringArgumentType.getString(ctx,"input");
                    try {
                        String output = Calculate.display(Calculate.calculate(input.trim().split("\\s+")));
                        return send(ctx.getSource(),output,1);
                    } catch (IllegalArgumentException | ArithmeticException invalid) {
                        return send(ctx.getSource(),Calculate.USAGE,0);
                    }
                }));
        event.getDispatcher().register(command);
    }
    private static int send(CommandSourceStack source, String text,int result) {
        source.m_288197_(() -> Component.m_237113_(text),false);
        return result;
    }
}
