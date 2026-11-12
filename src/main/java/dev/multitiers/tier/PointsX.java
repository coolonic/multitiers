package dev.multitiers.tier;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.multitiers.config.Config;
import dev.multitiers.gui.Theme;
import dev.multitiers.gui.TiersView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class PointsX {
   private static final int[][] HQ = new int[][]{{70, 50, 60}, {40, 20, 30}, {15, 8, 10}, {6, 4, 5}, {3, 1, 2}};

   private PointsX() {
   }

   public static double exact(Ranking var0, TierList var1) {
      if (var1 == TierList.PVPHQ) {
         return var0.points(var1);
      } else if (var0.pos() == 2) {
         Ranking var2 = new Ranking(var0.mode(), var0.tier(), 0, var0.tier(), 0, 0L, var0.retired());
         Ranking var3 = new Ranking(var0.mode(), var0.tier(), 1, var0.tier(), 1, 0L, var0.retired());
         return (var2.points(var1) + var3.points(var1)) / 2.0;
      } else {
         return var0.points(var1);
      }
   }

   public static int total(List<Ranking> var0, TierList var1) {
      double var2 = 0.0;

      for (Ranking var5 : var0) {
         var2 += exact(var5, var1);
      }

      return (int)Math.round(var2);
   }

   public static int clear() {
      return Theme.isLight() ? 16777215 : 0;
   }

   public static String rank(int var0) {
      return var0 > 0 ? "#" + var0 : "";
   }

   public static TierProfile same(UUID var0, TierList var1, TierProfile var2) {
      return var2;
   }

   public static int lm(int var0) {
      int var1 = var0 >>> 24;
      if (var1 == 0) {
         return var0;
      } else {
         if (var1 < 250) {
            int var2 = var0 >> 16 & 0xFF;
            int var3 = var0 >> 8 & 0xFF;
            int var4 = var0 & 0xFF;
            int var5 = Math.max(var2, Math.max(var3, var4));
            int var6 = Math.min(var2, Math.min(var3, var4));
            if (var5 - var6 < 28) {
               if ((var5 + var6) / 2 < 128) {
                  return var1 << 24 | 16777215;
               }

               return Math.min(255, (int)(var1 * 0.7)) << 24 | 6583435;
            }
         }

         return Theme.hsl(var0);
      }
   }

   public static String fmt(TierProfile var0) {
      if (var0.list() == TierList.PVPHQ) {
         return var0.points() + " pts";
      } else {
         double var1 = 0.0;

         for (Ranking var4 : var0.rankings()) {
            var1 += exact(var4, var0.list());
         }

         String var5;
         if (Math.abs(var1 - var0.points()) < 1.0) {
            var5 = var1 == Math.rint(var1) ? String.valueOf((long)var1) : String.valueOf(var1);
         } else {
            var5 = String.valueOf(var0.points());
         }

         return var5 + " pts";
      }
   }

   public static String mode(String var0) {
      return var0.equals("ht_cart") ? "cart" : var0;
   }

   public static int hq(Ranking var0) {
      int var1 = var0.tier();
      if (var1 >= 1 && var1 <= 5) {
         int var2 = var0.pos();
         return HQ[var1 - 1][var2 == 0 ? 0 : (var2 == 1 ? 1 : 2)];
      } else {
         return 0;
      }
   }

   public static String region(JsonObject var0) {
      try {
         JsonElement var1 = var0.get("closestRegion");
         if (var1 != null && var1.isJsonPrimitive()) {
            String var2 = var1.getAsString().toUpperCase(Locale.ROOT).replace(' ', '_');
            switch (var2) {
               case "ASHBURN":
               case "CHICAGO":
               case "DALLAS":
               case "LOS_ANGELES":
               case "MIAMI":
               case "MONTREAL":
               case "PORTLAND":
               case "NEW_YORK":
               case "SEATTLE":
               case "ATLANTA":
               case "SAN_JOSE":
               case "TORONTO":
               case "DENVER":
               case "PHOENIX":
               case "SILICON_VALLEY":
               case "VANCOUVER":
               case "MEXICO_CITY":
                  return "NA";
               case "FRANKFURT":
               case "LONDON":
               case "PARIS":
               case "WARSAW":
               case "AMSTERDAM":
               case "MADRID":
               case "STOCKHOLM":
               case "MILAN":
               case "FALKENSTEIN":
               case "HELSINKI":
               case "VIENNA":
               case "ZURICH":
               case "DUBLIN":
               case "MANCHESTER":
               case "ISTANBUL":
               case "BUCHAREST":
                  return "EU";
               case "SAO_PAULO":
               case "BUENOS_AIRES":
               case "SANTIAGO":
               case "BOGOTA":
               case "LIMA":
                  return "SA";
               case "SINGAPORE":
               case "TOKYO":
               case "SEOUL":
               case "MUMBAI":
               case "HONG_KONG":
               case "DELHI":
               case "BANGALORE":
               case "OSAKA":
               case "JAKARTA":
               case "MANILA":
               case "BANGKOK":
                  return "AS";
               case "SYDNEY":
               case "MELBOURNE":
               case "AUCKLAND":
               case "PERTH":
                  return "AU";
            }
         }
      } catch (RuntimeException var5) {
      }

      return "??";
   }

   public static String sepName() {
      return Config.get().separator ? " | " : " ";
   }

   public static String sepTags() {
      return Config.get().separator ? " · " : " ";
   }

   public static TiersView.Setting sepSetting() {
      return new TiersView.Setting("separator", "Separator", TiersView.Kind.TOGGLE, () -> Config.get().separator, null, () -> {
         Config var0 = Config.get();
         var0.separator = !var0.separator;
         Config.save();
      }, "Show the | and · separators between tiers and the player name");
   }

   public static int bg(int var0) {
      return Theme.isLight() ? 0 : var0;
   }

   public static void resetLive() {
      PvphqRank.reset();
      PvphqTr.reset();
      Placement.reset();
   }

   public static String joinDistinct(CharSequence var0, Iterable<? extends CharSequence> var1) {
      LinkedHashMap var2 = new LinkedHashMap();

      for (CharSequence var4 : var1) {
         String var5 = String.valueOf(var4);
         var2.putIfAbsent(var5.toLowerCase(Locale.ROOT), var5);
      }

      return String.join(var0, var2.values());
   }

   public static TiersView.Setting overrideSetting() {
      return new TiersView.Setting(
         "nametagoverride",
         "Nametag override",
         TiersView.Kind.TOGGLE,
         () -> Config.get().nametagOverride,
         null,
         () -> {
            Config var0 = Config.get();
            var0.nametagOverride = !var0.nametagOverride;
            Config.save();
         },
         "Hides the server's own nametags (floating labels, ranks and prefixes) and draws only MultiTiers' nametag: name + tiers.\nUse this on servers like Stray where the tiers otherwise don't show.\nNametags must be on."
      );
   }

   public static void migrate() {
      try {
         Config var0 = Config.get();
         if (var0 != null && !var0.detectV2) {
            var0.autoDetect = true;
            var0.displayMode = DisplayMode.HIGHEST;
            var0.detectV2 = true;
            Config.save();
         }
      } catch (Throwable var1) {
      }
   }
}
