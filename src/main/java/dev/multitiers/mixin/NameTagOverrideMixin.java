package dev.multitiers.mixin;

import dev.multitiers.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AvatarRenderer.class)
public abstract class NameTagOverrideMixin {
   @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
   private void multitiers$forceNameTag(Avatar var1, double var2, CallbackInfoReturnable<Boolean> var4) {
      Config var5 = Config.get();
      if (var5 != null && var5.nametags && var5.nametagOverride) {
         Entity var6 = Minecraft.getInstance().getCameraEntity();
         if (var1 != var6) {
            if (!(var2 > 4096.0)) {
               var4.setReturnValue(Boolean.TRUE);
            }
         }
      }
   }
}
