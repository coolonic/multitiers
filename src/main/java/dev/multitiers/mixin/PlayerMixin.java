package dev.multitiers.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.multitiers.config.Config;
import dev.multitiers.tier.TierText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class PlayerMixin {
   @ModifyReturnValue(method = "getDisplayName", at = @At("RETURN"))
   private Component multitiers$addTiers(Component original) {
      Player self = (Player)(Object)this;
      return Config.get().nametags && self.level().isClientSide() ? TierText.decorate(self.getUUID(), self.getScoreboardName(), original) : original;
   }
}
