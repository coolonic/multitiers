package dev.multitiers.tier;

import java.util.Locale;
import java.util.Map;

public final class Labels {
   private static final Map<String, String> ABBR = Map.of(
      "HT Mace", "HTM", "LT Mace", "LTM", "Rocket Mace", "RKM", "Rod Mace", "RDM", "OG Mace", "OGM", "OG Vanilla", "OGV", "Neth OP", "NOP"
   );
   private static final Map<String, String> SHORT = Map.of("HT Mace", "HTM", "LT Mace", "LTM", "Rocket Mace", "RKM", "Rod Mace", "RDM", "OG Mace", "OGM");

   private Labels() {
   }

   public static String title(String var0) {
      return var0 == null ? null : var0.replaceAll("([a-z])([A-Z])", "$1 $2");
   }

   public static String shortTitle(TierList.Mode var0) {
      if (var0.id().equals("spear-mace")) {
         return "SPM";
      } else {
         String var1 = var0.title();
         String var2 = SHORT.get(var1);
         return var2 != null ? var2 : var1;
      }
   }

   /** The name with nothing shortened, for places that have room for it. */
   public static String longName(TierList.Mode mode) {
      return mode.title().replaceAll("\\bDia\\b", "Diamond").replaceAll("\\bNeth\\b", "Netherite");
   }

   public static String alias(String var0) {
      if (var0 == null) {
         return null;
      } else {
         String var1 = var0.toLowerCase(Locale.ROOT);
         return !var1.equals("neth_op") && !var1.equals("neth-op") && !var1.equals("nethop") ? var0 : "nethop";
      }
   }

   public static String abbr(String var0) {
      if ("Neth Pot".equals(var0)) {
         return "Neth Pot";
      } else {
         String var1 = ABBR.get(var0);
         if (var1 != null) {
            return var1;
         } else {
            String[] var2 = var0.split("\\s+");
            if (var2.length > 1) {
               StringBuilder var3 = new StringBuilder();

               for (String var7 : var2) {
                  if (!var7.isEmpty() && var3.length() < 3) {
                     var3.append(Character.toUpperCase(var7.charAt(0)));
                  }
               }

               return var3.toString();
            } else {
               return var0.length() <= 3 ? var0.toUpperCase() : var0.substring(0, 3).toUpperCase();
            }
         }
      }
   }

   public static String prettify(String var0) {
      if (var0.equalsIgnoreCase("nethop")) {
         return "Neth OP";
      } else {
         StringBuilder var1 = new StringBuilder();

         for (String var5 : var0.split("[_-]")) {
            if (!var5.isEmpty()) {
               if (!var1.isEmpty()) {
                  var1.append(' ');
               }

               String var6 = var5.toLowerCase(Locale.ROOT);
               switch (var6) {
                  case "ht":
                  case "lt":
                  case "mt":
                  case "og":
                  case "op":
                     var1.append(var5.toUpperCase(Locale.ROOT));
                     break;
                  default:
                     var1.append(Character.toUpperCase(var5.charAt(0))).append(var5.substring(1));
               }
            }
         }

         return var1.toString();
      }
   }

   public static String pointsLine(Ranking var0, TierList var1) {
      Ranking scored = var0.counted(var1);
      String line = basePointsLine(scored, var1);
      return scored == var0 ? line : line + " (from peak " + var0.peakLabel() + ")";
   }

   private static String basePointsLine(Ranking var0, TierList var1) {
      if (var1 != TierList.TIERTESTS && var1 != TierList.PVPHQ && var0.pos() == 2) {
         double var2 = new Ranking(var0.mode(), var0.tier(), 0, var0.tier(), 0, 0L, false).points(var1);
         double var4 = new Ranking(var0.mode(), var0.tier(), 1, var0.tier(), 1, 0L, false).points(var1);
         double var6 = (var2 + var4) / 2.0;
         return "Points: " + (var6 == Math.rint(var6) ? String.valueOf((int)var6) : String.valueOf(var6));
      } else {
         return "Points: " + var0.points(var1);
      }
   }
}
