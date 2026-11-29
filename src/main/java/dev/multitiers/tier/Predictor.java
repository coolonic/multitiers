package dev.multitiers.tier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;

public final class Predictor {
   private static final double MIN_AGE_MONTHS = 2.0;
   private static final double FULL_STALE_MONTHS = 6.0;
   private static final double ANCHOR_NEWER_DAYS = 30.0;
   private static final double MIN_RELATED = 0.35;
   private static final int MAX_SHIFT = 3;
   private static final double SECONDS_PER_MONTH = 2630016.0;

   private Predictor() {
   }

   public static List<Predictor.Estimate> estimate(Map<TierList, List<Ranking>> byList, long nowSeconds) {
      List<Predictor.Estimate> out = new ArrayList<>();

      for (Entry<TierList, List<Ranking>> entry : byList.entrySet()) {
         for (Ranking base : entry.getValue()) {
            Predictor.Estimate e = estimateOne(entry.getKey(), base, byList, nowSeconds);
            if (e != null) {
               out.add(e);
            }
         }
      }

      out.sort(Comparator.<Predictor.Estimate>comparingInt(ex -> -Math.abs(ex.shift())).thenComparingInt(ex -> -ex.months()));
      return out;
   }

   private static Predictor.Estimate estimateOne(TierList list, Ranking base, Map<TierList, List<Ranking>> byList, long now) {
      if (!base.retired() && base.attained() > 0L) {
         double ageMonths = (now - base.attained()) / 2630016.0;
         if (ageMonths < 2.0) {
            return null;
         }

         String family = family(base.mode());
         double weightSum = 0.0;
         double gapSum = 0.0;
         double bestRel = 0.0;
         double bestAnchorFresh = 0.0;
         Ranking bestAnchor = null;
         TierList bestAnchorList = null;
         List<Predictor.Anchor> anchors = new ArrayList<>();

         for (Entry<TierList, List<Ranking>> entry : byList.entrySet()) {
            for (Ranking other : entry.getValue()) {
               if (other != base && !other.retired() && other.attained() > 0L && !((other.attained() - base.attained()) / 86400.0 < 30.0)) {
                  double rel = relatedness(family, family(other.mode()));
                  if (!(rel < 0.35)) {
                     double anchorAge = (now - other.attained()) / 2630016.0;
                     double fresh = Math.max(0.35, Math.min(1.0, 1.0 - (anchorAge - 2.0) / 10.0));
                     double weight = rel * fresh;
                     weightSum += weight;
                      gapSum += weight * (halfSteps(base) - halfSteps(other));
                     anchors.add(new Predictor.Anchor(entry.getKey(), other, rel, fresh, halfSteps(base) - halfSteps(other)));
                     if (weight > bestRel * bestAnchorFresh || bestAnchor == null) {
                        bestRel = rel;
                        bestAnchorFresh = fresh;
                        bestAnchor = other;
                        bestAnchorList = entry.getKey();
                     }
                  }
               }
            }
         }

         if (bestAnchor != null && !(weightSum <= 0.0)) {
            double stale = Math.min(1.0, ageMonths / 6.0);
            double shiftExact = gapSum / weightSum * bestRel * stale;
            int shift = (int)Math.round(shiftExact);
            shift = Math.max(-3, Math.min(3, shift));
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

            // The reason we show has to point the same way as the estimate.
            int direction = Integer.signum(shift);
            Predictor.Anchor reason = anchors.stream()
               .filter(a -> Math.signum(a.gap()) == direction)
               .max(Comparator.comparingDouble(a -> a.relatedness() * a.fresh()))
               .orElseThrow();
            double conf = reason.relatedness() * reason.fresh() * (0.6 + 0.4 * stale);
            int confidence = conf >= 0.6 ? 3 : (conf >= 0.4 ? 2 : 1);
            return new Predictor.Estimate(
               list, list.mode(base.mode()), base, tier, pos, shift, confidence, (int)Math.round(ageMonths), reason.list(), reason.ranking(), reason.relatedness()
            );
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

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
      } else {
         return id.contains("cart") ? "cart" : id;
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
         case "sword" -> {
            switch (b) {
               case "uhc":
                  yield 0.7;
               case "axe":
                  yield 0.6;
               case "pot":
               case "nethpot":
                  yield 0.4;
               case "smp":
                  yield 0.4;
               case "mace":
                  yield 0.4;
               default:
                  yield 0.0;
            }
         }
         case "axe" -> {
            switch (b) {
               case "uhc":
                  yield 0.5;
               case "mace":
                  yield 0.4;
               case "smp":
                  yield 0.4;
               default:
                  yield 0.0;
            }
         }
         case "uhc" -> {
            switch (b) {
               case "smp":
                  yield 0.4;
               case "pot":
                  yield 0.35;
               default:
                  yield 0.0;
            }
         }
         case "crystal" -> {
            switch (b) {
               case "pot":
               case "nethpot":
                  yield 0.6;
               case "smp":
                  yield 0.5;
               case "cart":
                  yield 0.5;
               default:
                  yield 0.0;
            }
         }
         case "pot" -> {
            switch (b) {
               case "nethpot":
                  yield 0.8;
               case "smp":
                  yield 0.6;
               default:
                  yield 0.0;
            }
         }
         case "nethpot" -> {
            switch (b) {
               case "smp":
                  yield 0.5;
               default:
                  yield 0.0;
            }
         }
         case "mace" -> {
            switch (b) {
               case "smp":
                  yield 0.35;
               default:
                  yield 0.0;
            }
         }
         default -> 0.0;
      };
   }

   private record Anchor(TierList list, Ranking ranking, double relatedness, double fresh, double gap) {
   }

   public record Estimate(
      TierList list,
      TierList.Mode mode,
      Ranking base,
      int tier,
      int pos,
      int shift,
      int confidence,
      int months,
      TierList anchorList,
      Ranking anchor,
      double relatedness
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
}
