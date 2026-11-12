package dev.multitiers.mixin;

import dev.multitiers.config.Config;
import dev.multitiers.tier.TierText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.DisplayRenderer.TextDisplayRenderer;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.Display.TextDisplay.CachedInfo;
import net.minecraft.world.entity.Display.TextDisplay.CachedLine;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextDisplayRenderer.class)
public abstract class TextDisplayRendererMixin {
   @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Display$TextDisplay;Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;F)V", at = @At("RETURN"))
   private void multitiers$addTiers(TextDisplay entity, TextDisplayEntityRenderState state, float partialTick, CallbackInfo ci) {
      if (Config.get().nametags && state.cachedInfo != null) {
         if (entity.getVehicle() instanceof Player player) {
            List var13 = state.cachedInfo.lines();

            for (int i = 0; i < var13.size(); i++) {
               Component line = multitiers$toComponent(((CachedLine)var13.get(i)).contents());
               String text = line.getString();
               if (!text.isBlank() && text.contains(player.getScoreboardName())) {
                  Component modified = TierText.decorate(player.getUUID(), player.getScoreboardName(), line);
                  if (modified == line) {
                     return;
                  }

                  List<CachedLine> newLines = new ArrayList<>(var13);
                  newLines.set(i, new CachedLine(modified.getVisualOrderText(), Minecraft.getInstance().font.width(modified)));
                  int width = newLines.stream().mapToInt(CachedLine::width).max().orElse(state.cachedInfo.width());
                  state.cachedInfo = new CachedInfo(newLines, width);
                  return;
               }
            }
         }
      }
   }

   @Unique
   private static Component multitiers$toComponent(FormattedCharSequence seq) {
      MutableComponent out = Component.empty();
      seq.accept((index, style, codePoint) -> {
         out.append(Component.literal(Character.toString(codePoint)).withStyle(style));
         return true;
      });
      return out;
   }
}
