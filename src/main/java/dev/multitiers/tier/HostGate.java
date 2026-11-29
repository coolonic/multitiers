package dev.multitiers.tier;

import java.net.URI;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * One set of manners for every website the mod talks to: leave a gap between requests, and when a site says it is
 * busy, stop asking it for a while.
 */
final class HostGate {
   /** The gap between two requests to the same site. */
   private static final long SPACING_MS = 120L;
   /** PVPHQ throttles sooner than the others. */
   private static final long SLOW_SPACING_MS = 500L;
   private static final long FIRST_BACKOFF_MS = 20000L;
   private static final long MAX_BACKOFF_MS = 300000L;
   /** A caller waits this long for a turn; a longer ban fails straight away instead. */
   private static final long MAX_WAIT_MS = 8000L;
   static final HostGate SHARED = new HostGate(System::currentTimeMillis);

   private final LongSupplier clock;
   private final Map<String, State> hosts = new ConcurrentHashMap<>();

   private static final class State {
      long nextSlot;
      long blockedUntil;
      int strikes;
   }

   static final class Busy extends Exception {
      Busy(String host) {
         super(host + " asked us to slow down");
      }
   }

   HostGate(LongSupplier clock) {
      this.clock = clock;
   }

   /** Waits for this site's next free slot. */
   void await(String url) throws Busy, InterruptedException {
      long wait = this.reserve(url);
      if (wait > 0L) {
         Thread.sleep(wait);
      }
   }

   /** For background work that would rather sit out a ban than fail. */
   void awaitPatiently(String url) throws InterruptedException {
      while (true) {
         try {
            this.await(url);
            return;
         } catch (HostGate.Busy busy) {
            Thread.sleep(MAX_WAIT_MS);
         }
      }
   }

   /** Claims the next slot and returns how long until it starts. */
   long reserve(String url) throws Busy {
      String host = host(url);
      State state = this.hosts.computeIfAbsent(host, k -> new State());
      synchronized (state) {
         long now = this.clock.getAsLong();
         long start = Math.max(now, Math.max(state.nextSlot, state.blockedUntil));
         if (start - now > MAX_WAIT_MS) {
            throw new Busy(host);
         }

         state.nextSlot = start + (host.endsWith("pvphq.com") ? SLOW_SPACING_MS : SPACING_MS);
         return start - now;
      }
   }

   /** Report every response, so that "too many requests" and server errors are honoured. */
   void report(String url, HttpResponse<?> response) {
      this.report(url, response.statusCode(), number(response, "retry-after"), number(response, "x-ratelimit-remaining", 999L),
         number(response, "x-ratelimit-reset"));
   }

   void report(String url, int status, long retryAfterSeconds, long remaining, long resetSeconds) {
      State state = this.hosts.computeIfAbsent(host(url), k -> new State());
      synchronized (state) {
         long block = 0L;
         if (status == 429 || status >= 500) {
            // the site's own figure if it gives one, otherwise wait twice as long each time
            long backoff = Math.min(MAX_BACKOFF_MS, FIRST_BACKOFF_MS << Math.min(state.strikes, 8));
            long asked = Math.max(retryAfterSeconds, resetSeconds) * 1000L;
            block = status == 429 && asked > 0L ? asked : backoff;
            state.strikes++;
         } else {
            state.strikes = 0;
            if (remaining <= 8L) {
               block = (resetSeconds > 0L ? resetSeconds : 15L) * 1000L;
            }
         }

         if (block > 0L) {
            state.blockedUntil = Math.max(state.blockedUntil, this.clock.getAsLong() + block);
         }
      }
   }

   private static String host(String url) {
      String host = URI.create(url.replace(' ', '+')).getHost();
      return host == null ? url : host;
   }

   private static long number(HttpResponse<?> response, String header) {
      return number(response, header, 0L);
   }

   private static long number(HttpResponse<?> response, String header, long fallback) {
      try {
         return response.headers().firstValue(header).map(v -> (long)Double.parseDouble(v.trim())).orElse(fallback);
      } catch (NumberFormatException e) {
         return fallback;
      }
   }
}
