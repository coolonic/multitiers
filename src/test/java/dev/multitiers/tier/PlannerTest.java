package dev.multitiers.tier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlannerTest {
   private static Ranking r(String mode, int tier, int pos) {
      return new Ranking(mode, tier, pos, tier, pos, 0L, false);
   }

   @Test
   void onPeakListsTheTargetIsAboveThePeak() {
      Ranking lt3PeakedHt3 = new Ranking("sword", 3, 1, 3, 0, 0L, false);
      Planner.Step step = Planner.plan(TierList.MCTIERS, Map.of(TierList.MCTIERS, List.of(lt3PeakedHt3))).get(0);
      assertEquals("LT2", step.target().label());
      assertEquals(10.0, step.gain());
   }

   @Test
   void aTierHeldElsewhereIsWithinReachAndComesFirst() {
      var mine = Map.of(
         TierList.MCTIERS, List.of(r("pot", 2, 0), r("vanilla", 3, 1)),
         // PvPTiers calls MCTiers' vanilla "crystal"
         TierList.PVPTIERS, List.of(r("crystal", 2, 1))
      );
      List<Planner.Step> steps = Planner.plan(TierList.MCTIERS, mine);
      assertEquals("vanilla", steps.get(0).mode());
      assertTrue(steps.get(0).withinReach());
      assertFalse(steps.get(1).withinReach());
   }

   @Test
   void nothingAboveHighTierOne() {
      assertTrue(Planner.plan(TierList.MCTIERS, Map.of(TierList.MCTIERS, List.of(r("sword", 1, 0)))).isEmpty());
   }

   @Test
   void predictorQuotesAReasonPointingTheSameWay() {
      long month = 2630016L;
      long now = 100L * month;
      var mine = Map.of(
         TierList.MCTIERS, List.of(new Ranking("sword", 3, 1, 3, 1, now - 12 * month, false)),
         TierList.PVPTIERS, List.of(
            new Ranking("sword", 4, 1, 4, 1, now - 2 * month, false),
            new Ranking("uhc", 1, 0, 1, 0, now - 2 * month, false),
            new Ranking("axe", 1, 0, 1, 0, now - 2 * month, false)
         )
      );
      Predictor.Estimate estimate = Predictor.estimate(mine, now).stream().filter(e -> e.list() == TierList.MCTIERS).findFirst().orElseThrow();
      assertTrue(estimate.better());
      assertTrue(estimate.anchor().score() < estimate.base().score());
   }
}
