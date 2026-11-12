package dev.multitiers.mixin;

import dev.multitiers.config.Config;
import dev.multitiers.tier.TierText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class ServerNameTagMixin {
   private static boolean multitiers$on() {
      Config var0 = Config.get();
      return var0 != null && var0.nametags && var0.nametagOverride;
   }

   @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
   private void multitiers$hideServerTag(Entity var1, Frustum var2, double var3, double var5, double var7, CallbackInfoReturnable<Boolean> var9) {
      if (multitiers$on()) {
         boolean var10 = var1 instanceof TextDisplay;
         boolean var11 = var1 instanceof ArmorStand var12 && var12.getCustomName() != null;
         if (var10 || var11) {
            for (Entity var21 = var1.getVehicle(); var21 != null; var21 = var21.getVehicle()) {
               if (var21 instanceof Player) {
                  var9.setReturnValue(Boolean.FALSE);
                  return;
               }
            }

            ClientLevel var22 = Minecraft.getInstance().level;
            if (var22 != null) {
               for (AbstractClientPlayer var14 : var22.players()) {
                  double var15 = var1.getX() - var14.getX();
                  double var17 = var1.getZ() - var14.getZ();
                  double var19 = var1.getY() - var14.getY();
                  if (var15 * var15 + var17 * var17 <= 0.36 && var19 >= 1.2 && var19 <= 3.6) {
                     var9.setReturnValue(Boolean.FALSE);
                     return;
                  }
               }
            }
         }
      }
   }

   @Inject(method = "getNameTag", at = @At("HEAD"), cancellable = true)
   private void multitiers$plainName(Entity var1, CallbackInfoReturnable<Component> var2) {
      if (multitiers$on() && var1 instanceof Player var3) {
         String var4 = var3.getScoreboardName();
         var2.setReturnValue(TierText.decorate(var3.getUUID(), var4, Component.literal(var4)));
      }
   }
}
