package dev.multitiers.tier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class HostGateTest {
   private static final String URL = "https://example.net/api/a";
   private final AtomicLong now = new AtomicLong(1000000L);
   private final HostGate gate = new HostGate(this.now::get);

   @Test
   void requestsToOneSiteAreSpacedAndOtherSitesAreNot() throws Exception {
      assertEquals(0L, this.gate.reserve(URL));
      assertEquals(120L, this.gate.reserve(URL));
      assertEquals(0L, this.gate.reserve("https://example.org/b"));
   }

   @Test
   void tooManyRequestsBlocksForAsLongAsTheSiteSays() throws Exception {
      this.gate.report(URL, 429, 60L, 999L, 0L);
      assertThrows(HostGate.Busy.class, () -> this.gate.reserve(URL));
      this.now.addAndGet(60000L);
      assertEquals(0L, this.gate.reserve(URL));
   }

   @Test
   void repeatedFailuresWaitLonger() throws Exception {
      this.gate.report(URL, 503, 0L, 999L, 0L);
      this.now.addAndGet(20000L);
      assertEquals(0L, this.gate.reserve(URL));
      this.gate.report(URL, 503, 0L, 999L, 0L);
      this.now.addAndGet(20000L);
      // now 40 seconds, so 20 are left: too long to sit and wait
      assertThrows(HostGate.Busy.class, () -> this.gate.reserve(URL));
   }

   @Test
   void aNearlyUsedUpAllowancePausesBriefly() throws Exception {
      this.gate.report(URL, 200, 0L, 3L, 5L);
      assertEquals(5000L, this.gate.reserve(URL));
   }
}
