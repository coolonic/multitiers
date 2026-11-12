package dev.multitiers.tier;

import dev.multitiers.MultiTiers;
import dev.multitiers.config.Config;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.network.chat.HoverEvent.ShowText;

public final class TierText {
   private static final FontDescription ICON_FONT = new Resource(MultiTiers.id("icons"));
   private static final int SEPARATOR = -8947849;

   private TierText() {
   }

   public static Component glyph(char glyph) {
      return Component.literal(String.valueOf(glyph)).withStyle(Style.EMPTY.withFont(ICON_FONT).withColor(16777215));
   }

   public static Component logo(TierList list) {
      return (Component)(!list.hasLogo() ? Component.literal(list.displayName).withStyle(Style.EMPTY.withColor(list.accent)) : glyph(list.logoGlyph));
   }

   public static Component modeIcon(TierList list, String modeId) {
      TierList.Mode mode = list.mode(modeId);
      return (Component)(mode.glyph() != 0 ? glyph(mode.glyph()) : Component.literal(mode.title()).withStyle(Style.EMPTY.withColor(-5592406)));
   }

   public static Component tier(Ranking ranking) {
      return Component.literal(ranking.label()).withStyle(Style.EMPTY.withColor(ranking.color()));
   }

   public static Component decorate(UUID uuid, String name, Component original) {
      if (original == null) {
         return null;
      } else {
         Component tags = tags(uuid, name);
         if (tags == null) {
            return original;
         } else {
            Component sep = Component.literal(PointsX.sepName()).withStyle(Style.EMPTY.withColor(-8947849));
            return Config.get().prefix
               ? Component.empty().append(tags).append(sep).append(original)
               : Component.empty().append(original).append(sep).append(tags);
         }
      }
   }

   public static Component tags(UUID uuid, String name) {
      Config config = Config.get();
      if (!config.enabled) {
         return null;
      } else {
         MutableComponent out = null;

         for (TierList list : TierList.values()) {
            if (config.isEnabled(list)) {
               TierCache.Entry entry = TierCache.getForPlayer(uuid, name, list);
               if (entry != null && entry.profile() != null) {
                  List<Ranking> picks = List.of();
                  String detected = config.autoDetect ? KitDetector.active(list) : null;
                  if (detected != null) {
                     picks = entry.profile().selectMode(List.of(detected), config.showRetired);
                  }

                  if (KitPick.fallbackAllowed(picks.isEmpty())) {
                     picks = entry.profile().select(config.displayMode, config.showRetired);
                  }

                  if (!picks.isEmpty()) {
                     MutableComponent segment = Component.empty();
                     if (config.showListLogos) {
                        segment.append(logo(list)).append(" ");
                     }

                     boolean first = true;

                     for (Ranking ranking : picks) {
                        if (!first) {
                           segment.append(" ");
                        }

                        first = false;
                        MutableComponent pick = Component.empty();
                        if (config.showIcons && list.mode(ranking.mode()).glyph() != 0) {
                           pick.append(glyph(list.mode(ranking.mode()).glyph()));
                        }

                        pick.append(tier(ranking));
                        pick.withStyle(
                           Style.EMPTY
                              .withHoverEvent(new ShowText(Component.literal(list.mode(ranking.mode()).title()).withStyle(Style.EMPTY.withColor(-5592406))))
                        );
                        segment.append(pick);
                     }

                     if (out == null) {
                        out = segment;
                     } else {
                        out = Component.empty()
                           .append(out)
                           .append(Component.literal(PointsX.sepTags()).withStyle(Style.EMPTY.withColor(-8947849)))
                           .append(segment);
                     }
                  }
               }
            }
         }

         return out;
      }
   }
}
