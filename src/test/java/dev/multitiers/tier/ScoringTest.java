package dev.multitiers.tier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Points and ordering. The expected numbers were checked against the tier lists' own totals. */
class ScoringTest {
   private static Ranking current(int tier, int pos, int peakTier, int peakPos) {
      return new Ranking("sword", tier, pos, peakTier, peakPos, 0L, false);
   }

   @Test
   void profileListsScoreThePeak() {
      Ranking ht2PeakedLt1 = current(2, 0, 1, 1);
      assertEquals(45, ht2PeakedLt1.points(TierList.MCTIERS));
      assertEquals(45, ht2PeakedLt1.points(TierList.SUBTIERS));
      assertEquals(44, ht2PeakedLt1.points(TierList.PVPTIERS));
   }

   @Test
   void maceSubmodesScoresWhicheverIsBetter() {
      assertEquals(60, current(1, 0, 2, 0).points(TierList.MACE_SUBMODES));
      assertEquals(60, current(2, 0, 1, 0).points(TierList.MACE_SUBMODES));
   }

   @Test
   void pvphqIgnoresThePeak() {
      assertEquals(15, current(3, 0, 1, 0).points(TierList.PVPHQ));
   }

   @Test
   void profilesListBestTierFirst() {
      TierProfile profile = TierProfile.of(TierList.MCTIERS, "p", "NA", 0, 0, List.of(
         new Ranking("axe", 4, 1, 4, 1, 0L, false),
         new Ranking("pot", 2, 0, 2, 0, 0L, true),
         new Ranking("smp", 2, 0, 2, 0, 0L, false),
         new Ranking("mace", 3, 0, 3, 0, 0L, false)
      ));
      // equal tiers: active before retired
      assertEquals(List.of("smp", "pot", "mace", "axe"), profile.rankings().stream().map(Ranking::mode).toList());
   }

   @Test
   void diskCacheRoundTripsAndExpires() {
      TierProfile profile = TierProfile.of(TierList.SUBTIERS, "p", "EU", 12, 7, List.of(new Ranking("bow", 3, 0, 2, 1, 99L, true)));
      var json = DiskCache.toJson(profile, 1000L);
      assertEquals(profile, DiskCache.fromJson(TierList.SUBTIERS, json, 1000L + DiskCache.MAX_AGE_MS));
      assertNull(DiskCache.fromJson(TierList.SUBTIERS, json, 1001L + DiskCache.MAX_AGE_MS));
   }
}
