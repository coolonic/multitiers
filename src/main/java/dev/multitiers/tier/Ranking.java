package dev.multitiers.tier;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;

public record Ranking(String mode, int tier, int pos, int peakTier, int peakPos, long attained, boolean retired, boolean graded) {
   public static final int RETIRED_COLOR = -6105345;
   private static final String[] GRADES = new String[]{"S", "A+", "A-", "B+", "B-", "C+", "C-", "D+", "D-", "F"};

   public Ranking(String var1, int var2, int var3, int var4, int var5, long var6, boolean var8) {
      this(var1, var2, var3, var4, var5, var6, var8, false);
   }

   public static Ranking parse(String var0, JsonObject var1) {
      int var2 = var1.get("tier").getAsInt();
      int var3 = var1.get("pos").getAsInt();
      return new Ranking(
         var0,
         var2,
         var3,
         intOr(var1.get("peak_tier"), var2),
         intOr(var1.get("peak_pos"), var3),
         var1.has("attained") && !var1.get("attained").isJsonNull() ? var1.get("attained").getAsLong() : 0L,
         var1.has("retired") && !var1.get("retired").isJsonNull() && var1.get("retired").getAsBoolean()
      );
   }

   public static Ranking parseLabel(String var0, String var1, boolean var2) {
      if (var1 != null && var1.length() == 3 && var1.charAt(1) == 'T') {
         byte var3 = switch (var1.charAt(0)) {
            case 'H' -> 0;
            case 'L' -> 1;
            case 'M' -> 2;
            default -> -1;
         };
         int var4 = var1.charAt(2) - '0';
         return var3 >= 0 && var4 >= 1 && var4 <= 6 ? new Ranking(var0, var4, var3, var4, var3, 0L, var2) : null;
      } else {
         return null;
      }
   }

   public static Ranking parseGrade(String var0, String var1, boolean var2) {
      if (var1 == null) {
         return null;
      } else {
         String var4 = var1.trim().toUpperCase(Locale.ROOT);

         String var3 = switch (var4) {
            case "S" -> "HT1";
            case "A_PLUS" -> "LT1";
            case "A_MINUS" -> "HT2";
            case "B_PLUS" -> "LT2";
            case "B_MINUS" -> "HT3";
            case "C_PLUS" -> "LT3";
            case "C_MINUS" -> "HT4";
            case "D_PLUS" -> "LT4";
            case "D_MINUS" -> "HT5";
            case "F" -> "LT5";
            default -> null;
         };
         if (var3 == null) {
            return null;
         } else {
            Ranking var6 = parseLabel(var0, var3, var2);
            return var6 == null ? null : new Ranking(var6.mode, var6.tier, var6.pos, var6.peakTier, var6.peakPos, var6.attained, var6.retired, true);
         }
      }
   }

   private static int intOr(JsonElement var0, int var1) {
      return var0 != null && !var0.isJsonNull() ? var0.getAsInt() : var1;
   }

   public int score() {
      return this.tier * 3 + divisionOrder(this.pos);
   }

   private static int divisionOrder(int var0) {
      return var0 == 0 ? 0 : (var0 == 2 ? 1 : 2);
   }

   public boolean hasPeak() {
      return this.peakTier != this.tier || this.peakPos != this.pos;
   }

   public String label() {
      return (this.retired ? "R" : "") + this.shown(this.tier, this.pos);
   }

   public String peakLabel() {
      return this.shown(this.peakTier, this.peakPos);
   }

   private String shown(int var1, int var2) {
      if (this.graded) {
         int var3 = (var1 - 1) * 2 + (var2 == 0 ? 0 : 1);
         if (var3 >= 0 && var3 < GRADES.length) {
            return GRADES[var3];
         }
      }

      return label(var1, var2);
   }

   public int color() {
      return this.retired ? -6105345 : color(this.tier, this.pos);
   }

   public int peakColor() {
      return color(this.peakTier, this.peakPos);
   }

   private int tiertestsPoints() {
      if (this.pos == 2) {
         return (
               new Ranking(this.mode, this.tier, 0, this.tier, 0, 0L, this.retired).tiertestsPoints()
                  + new Ranking(this.mode, this.tier, 1, this.tier, 1, 0L, this.retired).tiertestsPoints()
            )
            / 2;
      } else {
         byte var1 = switch (this.tier * 3 + divisionOrder(this.pos)) {
            case 3 -> 100;
            default -> 0;
            case 5 -> 75;
            case 6 -> 50;
            case 8 -> 30;
            case 9 -> 15;
            case 11 -> 10;
            case 12 -> 7;
            case 14 -> 5;
            case 15 -> 3;
            case 17 -> 1;
         };
         if (!this.retired) {
            return var1;
         } else {
            return this.tier != 1 && (this.tier != 2 || this.pos != 0) ? 0 : var1 / 2;
         }
      }
   }

   /**
    * The tier a list awards points for. MCTiers, PvPTiers and SubTiers score the peak tier; Mace Submodes scores
    * whichever of current and peak is better; the other lists score the current tier. Checked against each site's
    * own totals in November 2026.
    */
   public Ranking counted(TierList list) {
      boolean usePeak = switch (list) {
         case MCTIERS, PVPTIERS, SUBTIERS -> true;
         case MACE_SUBMODES -> this.peakTier * 3 + divisionOrder(this.peakPos) < this.score();
         default -> false;
      };
      return usePeak && this.hasPeak()
         ? new Ranking(this.mode, this.peakTier, this.peakPos, this.peakTier, this.peakPos, this.attained, this.retired, this.graded)
         : this;
   }

   public int points(TierList var1) {
      Ranking scored = this.counted(var1);
      if (scored != this) {
         return scored.points(var1);
      }

      if (var1 == TierList.PVPHQ) {
         return PointsX.hq(this);
      } else if (var1 == TierList.TIERTESTS) {
         return this.tiertestsPoints();
      } else {
         boolean var2 = var1 == TierList.PVPTIERS;
         if (this.pos == 2) {
            return (
                  new Ranking(this.mode, this.tier, 0, this.tier, 0, 0L, false).points(var1)
                     + new Ranking(this.mode, this.tier, 1, this.tier, 1, 0L, false).points(var1)
               )
               / 2;
         } else {
            return switch (this.tier) {
               case 1 -> this.pos == 0 ? 60 : (var2 ? 44 : 45);
               case 2 -> this.pos == 0 ? (var2 ? 28 : 30) : (var2 ? 16 : 20);
               case 3 -> this.pos == 0 ? 10 : 6;
               case 4 -> this.pos == 0 ? 4 : 3;
               case 5 -> this.pos == 0 ? 2 : 1;
               default -> 0;
            };
         }
      }
   }

   public static String label(int var0, int var1) {
      return (var1 == 0 ? "HT" : (var1 == 2 ? "MT" : "LT")) + var0;
   }

   public static int color(int var0, int var1) {
      if (var1 == 2) {
         return mix(color(var0, 0), color(var0, 1));
      } else {
         boolean var2 = var1 == 0;

         return switch (var0) {
            case 1 -> var2 ? -1525190 : -2772139;
            case 2 -> var2 ? -3877913 : -6248526;
            case 3 -> var2 ? -483494 : -3769534;
            case 4 -> var2 ? -8293222 : -10134663;
            case 5 -> var2 ? -7372120 : -10134663;
            default -> -5592406;
         };
      }
   }

   private static int mix(int var0, int var1) {
      int var2 = ((var0 >> 16 & 0xFF) + (var1 >> 16 & 0xFF)) / 2;
      int var3 = ((var0 >> 8 & 0xFF) + (var1 >> 8 & 0xFF)) / 2;
      int var4 = ((var0 & 0xFF) + (var1 & 0xFF)) / 2;
      return 0xFF000000 | var2 << 16 | var3 << 8 | var4;
   }
}
