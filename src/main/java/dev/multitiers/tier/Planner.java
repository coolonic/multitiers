package dev.multitiers.tier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Which test would add the most points. For each kit on each list it takes the next tier up from the one that
 * currently counts (peak or current, see {@link Ranking#counted}) and works out what the total would gain.
 */
public final class Planner {
   /** MCPVP only adds up your best nine kits. */
   private static final int MCPVP_COUNTED = 9;

   private Planner() {
   }

   /**
    * @param current your ranking that counts for points, or null if unranked in the kit
    * @param proof your ranking elsewhere in the same kit that is already at the target or better, or null
    */
   public record Step(TierList list, String mode, Ranking current, Ranking target, double gain, TierList proofList, Ranking proof) {
      public boolean withinReach() {
         return this.proof != null;
      }
   }

   /**
    * Steps for one list, best first: ones you've already shown you can do on another list, then by points.
    *
    * @param mine your rankings on every list that answered; a list that isn't a key is skipped (not loaded)
    */
   public static List<Step> plan(TierList list, Map<TierList, List<Ranking>> mine) {
      List<Ranking> own = mine.get(list);
      if (own == null) {
         return List.of();
      }

      List<Step> out = new ArrayList<>();

      for (Ranking r : own) {
         Ranking current = r.counted(list);
         Ranking target = next(list, current);
         if (target != null) {
            add(out, list, own, r, current, target, mine);
         }
      }

      // Kits you're not ranked in here, but are ranked in somewhere else.
      for (String mode : list.modeIds()) {
         if (own.stream().noneMatch(r -> r.mode().equals(mode))) {
            Ranking best = null;

            for (Map.Entry<TierList, List<Ranking>> other : mine.entrySet()) {
               for (Ranking r : other.getValue()) {
                  if (other.getKey() != list && !r.retired() && kit(r.mode()).equals(kit(mode)) && (best == null || r.score() < best.score())) {
                     best = r;
                  }
               }
            }

            if (best != null) {
               Ranking target = tier(mode, best.tier(), best.pos() == 2 && !hasMid(list) ? 1 : best.pos(), list == TierList.TIERTESTS);
               add(out, list, own, null, null, target, mine);
            }
         }
      }

      out.sort(
         Comparator.<Step, Boolean>comparing(s -> !s.withinReach())
            .thenComparing(s -> -s.gain())
            .thenComparing(s -> -s.target().score())
      );
      return out;
   }

   private static void add(
      List<Step> out, TierList list, List<Ranking> own, Ranking raw, Ranking current, Ranking target, Map<TierList, List<Ranking>> mine
   ) {
      double gain = total(list, own, raw, target) - total(list, own, null, null);
      if (gain <= 0.0) {
         return;
      }

      TierList proofList = null;
      Ranking proof = null;

      for (Map.Entry<TierList, List<Ranking>> other : mine.entrySet()) {
         for (Ranking r : other.getValue()) {
            if (other.getKey() != list
               && !r.retired()
               && kit(r.mode()).equals(kit(target.mode()))
               && r.score() <= target.score()
               && (proof == null || r.score() < proof.score())) {
               proof = r;
               proofList = other.getKey();
            }
         }
      }

      out.add(new Step(list, target.mode(), current, target, gain, proofList, proof));
   }

   /** The list total with {@code replaced} swapped for (or, if null, joined by) {@code added}. */
   private static double total(TierList list, List<Ranking> own, Ranking replaced, Ranking added) {
      List<Double> values = new ArrayList<>();

      for (Ranking r : own) {
         if (r != replaced) {
            values.add(PointsX.exact(r, list));
         }
      }

      if (added != null) {
         values.add(PointsX.exact(added, list));
      }

      values.sort(Collections.reverseOrder());
      int counted = list == TierList.MCPVP ? Math.min(MCPVP_COUNTED, values.size()) : values.size();
      double sum = 0.0;

      for (int i = 0; i < counted; i++) {
         sum += values.get(i);
      }

      return sum;
   }

   private static boolean hasMid(TierList list) {
      return list == TierList.PVPHQ || list == TierList.MCPVP;
   }

   /** One step up: LT3, (MT3 on lists that have it), HT3, LT2, ... HT1 has nowhere to go. */
   private static Ranking next(TierList list, Ranking r) {
      int tier = r.tier();
      int pos = switch (r.pos()) {
         case 1 -> hasMid(list) ? 2 : 0;
         case 2 -> 0;
         default -> {
            tier--;
            yield 1;
         }
      };
      return tier < 1 ? null : tier(r.mode(), tier, pos, r.graded());
   }

   private static Ranking tier(String mode, int tier, int pos, boolean graded) {
      return new Ranking(mode, tier, pos, tier, pos, 0L, false, graded);
   }

   /** The same kit goes by different ids on different lists. */
   static String kit(String mode) {
      String id = mode.toLowerCase(Locale.ROOT).replace('-', '_');

      return switch (id) {
         case "vanilla" -> "crystal";
         case "nethop", "neth", "neth_pot", "netherite_pot" -> "nethpot";
         case "minecart" -> "cart";
         case "diamond_smp" -> "dia_smp";
         default -> id;
      };
   }
}
