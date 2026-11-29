package dev.multitiers;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.multitiers.config.Config;
import dev.multitiers.gui.DuelCard;
import dev.multitiers.gui.TiersScreen;
import dev.multitiers.tier.KitDetector;
import dev.multitiers.tier.PointsX;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MultiTiers implements ClientModInitializer {
   public static final String MOD_ID = "multitiers";
   public static final Logger LOGGER = LoggerFactory.getLogger("MultiTiers");
   public static final String VERSION = FabricLoader.getInstance()
      .getModContainer("multitiers")
      .map(m -> m.getMetadata().getVersion().getFriendlyString())
      .orElse("dev");
   private static Supplier<Screen> pendingScreen;
   public static Identifier id(String path) {
      return Identifier.fromNamespaceAndPath("multitiers", path);
   }

   public void onInitializeClient() {
      Config.load();
      HudElementRegistry.addLast(id("duel_card"), DuelCard::render);
      ClientCommandRegistrationCallback.EVENT
         .register(
            (ClientCommandRegistrationCallback)(dispatcher, registryAccess) -> dispatcher.register(
               (LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommandManager.literal("tiers").executes(ctx -> {
                  pendingScreen = () -> new TiersScreen(TiersScreen.Tab.PROFILE, null);
                  return 1;
               })).then(ClientCommandManager.argument("player", StringArgumentType.word()).executes(ctx -> {
                  String name = StringArgumentType.getString(ctx, "player");
                  pendingScreen = () -> new TiersScreen(TiersScreen.Tab.LOOKUP, name);
                  return 1;
               }))
            )
         );
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (client.player != null && Config.get().enabled && Config.get().autoDetect && client.player.tickCount % 10 == 0) {
            List<String> changed = KitDetector.update(client.player);
            if (!changed.isEmpty()) {
               client.gui.setOverlayMessage(Component.literal("Now displaying: " + PointsX.joinDistinct(", ", changed)), false);
            }
         }

         DuelCard.tick(client);
         if (pendingScreen != null) {
            Supplier<Screen> screen = pendingScreen;
            pendingScreen = null;
            client.setScreen(screen.get());
         }
      });
   }
}
