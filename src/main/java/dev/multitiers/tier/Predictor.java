package dev.multitiers.tier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Estimates where a stale ranking probably sits today.
 *
 * <p>Only two inputs: how long ago the tier was tested, and the player's more recent rankings in related kits.
 * Example: UHC tested 5 months ago at LT4 while Sword was tested recently at LT3. Sword transfers to UHC, so the
 * gap (Sword is better) is carried across, scaled by how related the kits are and how stale the old test is.
 */
public final class Predictor {
   /** Rankings younger than this are trusted as-is. */
   private static final double MIN_AGE_MONTHS = 2.0;
   /** A ranking is fully "stale" (full transfer) after this long. */
   private static final double FULL_STALE_MONTHS = 6.0;
   /** An anchor must have been tested at least this much after the ranking it corrects. */
   private static final double ANCHOR_NEWER_DAYS = 30.0;
   private static final double MIN_RELATED = 0.35;
   private static final int MAX_SHIFT = 3;
   private static final double SECONDS_PER_MONTH = 30.44 * 86400.0;

   private Predictor() {
   }

   public record Estimate(
      TierList list, TierList.Mode mode, Ranking base, int tier, int pos, int shift, int confidence, int months, TierList anchorList, Ranking anchor, double relatedness
   ) {
      public String label() {
         return new Ranking(this.base.mode(), this.tier, this.pos, this.tier, this.pos, 0L, false, this.base.graded()).label();
      }

      public int color() {
         return Ranking.color(this.tier, this.pos);
      }

      public boolean better() {
         return this.shift > 0;
      }
   }

   public static List<Estimate> estimate(Map<TierList, List<Ranking>> byList, long nowSeconds) {
      List<Estimate> out = new ArrayList<>();

      for (Map.Entry<TierList, List<Ranking>> entry : byList.entrySet()) {
         for (Ranking base : entry.getValue()) {
            Estimate e = estimateOne(entry.getKey(), base, byList, nowSeconds);
            if (e != null) {
               out.add(e);
            }
         }
      }

      out.sort(Comparator.comparingInt((Estimate e) -> -Math.abs(e.shift())).thenComparingInt(e -> -e.months()));
      return out;
   }

   private static Estimate estimateOne(TierList list, Ranking base, Map<TierList, List<Ranking>> byList, long now) {
      if (base.retired() || base.attained() <= 0L) {
         return null;
      }

      double ageMonths = (now - base.attained()) / SECONDS_PER_MONTH;
      if (ageMonths < MIN_AGE_MONTHS) {
         return null;
      }

      String family = family(base.mode());
      double weightSum = 0.0;
      double gapSum = 0.0;
      double bestRel = 0.0;
      double bestAnchorFresh = 0.0;
      Ranking bestAnchor = null;
      TierList bestAnchorList = null;

      for (Map.Entry<TierList, List<Ranking>> entry : byList.entrySet()) {
         for (Ranking other : entry.getValue()) {
            if (other == base || other.retired() || other.attained() <= 0L) {
               continue;
            }

            if ((other.attained() - base.attained()) / 86400.0 < ANCHOR_NEWER_DAYS) {
               continue;
            }

            double rel = relatedness(family, family(other.mode()));
            if (rel < MIN_RELATED) {
               continue;
            }

            double anchorAge = (now - other.attained()) / SECONDS_PER_MONTH;
            double fresh = Math.max(0.35, Math.min(1.0, 1.0 - (anchorAge - 2.0) / 10.0));
            double weight = rel * fresh;
            weightSum += weight;
            gapSum += weight * (halfSteps(base) - halfSteps(other));
            if (weight > bestRel * bestAnchorFresh || bestAnchor == null) {
               bestRel = rel;
               bestAnchorFresh = fresh;
               bestAnchor = other;
               bestAnchorList = entry.getKey();
            }
         }
      }

      if (bestAnchor == null || weightSum <= 0.0) {
         return null;
      }

      double stale = Math.min(1.0, ageMonths / FULL_STALE_MONTHS);
      double shiftExact = gapSum / weightSum * bestRel * stale;
      int shift = (int)Math.round(shiftExact);
      shift = Math.max(-MAX_SHIFT, Math.min(MAX_SHIFT, shift));
      if (shift == 0) {
         return null;
      }

      int est = (int)Math.round(halfSteps(base)) - shift;
      est = Math.max(2, Math.min(11, est));
      int tier = est / 2;
      int pos = est % 2 == 0 ? 0 : 1;
      if (tier == base.tier() && pos == (base.pos() == 0 ? 0 : 1) && base.pos() != 2) {
         return null;
      }

      double conf = bestRel * bestAnchorFresh * (0.6 + 0.4 * stale);
      int confidence = conf >= 0.6 ? 3 : (conf >= 0.4 ? 2 : 1);
      return new Estimate(list, list.mode(base.mode()), base, tier, pos, shift, confidence, (int)Math.round(ageMonths), bestAnchorList, bestAnchor, bestRel);
   }

   /** Lower is better. HT = 0, LT = 1 within a tier (so one step is half a tier); MT sits in the middle. */
   private static double halfSteps(Ranking r) {
      double within = r.pos() == 0 ? 0.0 : (r.pos() == 2 ? 0.5 : 1.0);
      return r.tier() * 2.0 + within;
   }

   private static String family(String modeId) {
      String id = modeId == null ? "" : modeId.toLowerCase(Locale.ROOT).replace('-', '_');
      if (id.contains("mace")) {
         return "mace";
      } else if (id.contains("neth") || id.equals("pot") || id.contains("netherite")) {
         return id.equals("pot") ? "pot" : "nethpot";
      } else if (id.contains("smp")) {
         return "smp";
      } else if (id.contains("crystal") || id.contains("vanilla")) {
         return "crystal";
      } else if (id.contains("cart")) {
         return "cart";
      } else {
         return id;
      }
   }

   private static double relatedness(String a, String b) {
      if (a.equals(b)) {
         return 0.9;
      }

      double v = pair(a, b);
      return v > 0.0 ? v : pair(b, a);
   }

   private static double pair(String a, String b) {
      return switch (a) {
         case "sword" -> switch (b) {
            case "uhc" -> 0.7;
            case "axe" -> 0.6;
            case "pot", "nethpot" -> 0.4;
            case "smp" -> 0.4;
            case "mace" -> 0.4;
            default -> 0.0;
         };
         case "axe" -> switch (b) {
            case "uhc" -> 0.5;
            case "mace" -> 0.4;
            case "smp" -> 0.4;
            default -> 0.0;
         };
         case "uhc" -> switch (b) {
            case "smp" -> 0.4;
            case "pot" -> 0.35;
            default -> 0.0;
         };
         case "crystal" -> switch (b) {
            case "pot", "nethpot" -> 0.6;
            case "smp" -> 0.5;
            case "cart" -> 0.5;
            default -> 0.0;
         };
         case "pot" -> switch (b) {
            case "nethpot" -> 0.8;
            case "smp" -> 0.6;
            default -> 0.0;
         };
         case "nethpot" -> switch (b) {
            case "smp" -> 0.5;
            default -> 0.0;
         };
         case "mace" -> switch (b) {
            case "smp" -> 0.35;
            default -> 0.0;
         };
         default -> 0.0;
      };
   }
}
