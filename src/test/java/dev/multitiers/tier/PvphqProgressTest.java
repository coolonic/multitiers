package dev.multitiers.tier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonParser;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The shapes below are the ones PVPHQ's player endpoint actually returns. */
class PvphqProgressTest {
   @Test
   void readsProgressSeriesAndRecalibration() {
      PvphqTr.record(UUID.randomUUID(), JsonParser.parseString("""
         {"name":"Someone","ranked":[
           {"gametype":"sword","tier":"HT3","nextTier":"LT2","tierProgress":27,"trTarget":119,"hasTr":true},
           {"gametype":"uhc","tier":"LT3","nextTier":"MT3","tierProgress":118,"trTarget":100,"hasTr":true,
            "testType":"PROMOTION","testTier":"MT3","testGames":1,"testTarget":3},
           {"gametype":"pot","tier":"HT4","nextTier":"LT3","tierProgress":-41,"trTarget":100,"hasTr":true},
           {"gametype":"axe","tier":"Recalibrating","recalibrating":true,"hasTr":false}
         ]}""").getAsJsonObject());

      assertEquals(27.0F / 119.0F, PvphqTr.progress("someone", "sword").fraction(), 0.001F);
      assertNull(PvphqTr.progress("someone", "sword").series());
      // over the target and below zero both stay inside the bar
      assertEquals(1.0F, PvphqTr.progress("someone", "uhc").fraction());
      assertEquals("Promotion to MT3: game 1 of 3", PvphqTr.progress("someone", "uhc").series());
      assertEquals(0.0F, PvphqTr.progress("someone", "pot").fraction());
      assertNull(PvphqTr.progress("someone", "axe"));
      assertNull(PvphqTr.progress("nobody", "sword"));
   }

   @Test
   void smpIsDetectedLikeAnyOtherKit() {
      assertEquals(KitDetector.Kit.SMP, KitPick.pickMain(null, KitDetector.Kit.SMP));
   }
}
