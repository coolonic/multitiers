package dev.multitiers.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.multitiers.config.Config;
import dev.multitiers.tier.TierText;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
   @ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
   private Component multitiers$addTiers(Component original, PlayerInfo entry) {
      return !Config.get().tabList ? original : TierText.decorate(entry.getProfile().id(), entry.getProfile().name(), original);
   }
}
