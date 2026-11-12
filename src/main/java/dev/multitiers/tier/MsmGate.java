package dev.multitiers.tier;

import java.net.http.HttpResponse;

final class MsmGate {
   private static final String HOST = "msm.macepvp.site";
   private static long blockedUntil;

   private MsmGate() {
   }

   private static boolean applies(String var0) {
      return var0 != null && var0.contains("msm.macepvp.site");
   }

   private static synchronized long pending() {
      return blockedUntil - System.currentTimeMillis();
   }

   static void before(String var0) throws Exception {
      if (applies(var0)) {
         long var1 = pending();
         if (var1 > 8000L) {
            throw new IllegalStateException("Mace Submodes API is busy, retrying shortly");
         } else {
            if (var1 > 0L) {
               Thread.sleep(var1);
            }
         }
      }
   }

   static void beforeBlocking() throws Exception {
      long var0 = pending();
      if (var0 > 0L) {
         Thread.sleep(Math.min(var0, 70000L));
      }
   }

   private static int num(HttpResponse<?> var0, String var1, int var2) {
      try {
         return var0.headers().firstValue(var1).map(var0x -> (int)Double.parseDouble(var0x.trim())).orElse(var2);
      } catch (RuntimeException var4) {
         return var2;
      }
   }

   static void after(HttpResponse<?> var0) {
      if (var0 != null) {
         int var1 = var0.statusCode();
         int var2 = num(var0, "x-ratelimit-remaining", 999);
         int var3 = num(var0, "x-ratelimit-reset", 0);
         int var4 = num(var0, "retry-after", 0);
         long var5 = 0L;
         if (var1 != 429 && var1 < 500) {
            if (var2 <= 8) {
               var5 = (var3 > 0 ? var3 : 15) * 1000L + 500L;
            }
         } else {
            var5 = (var4 > 0 ? var4 : (var3 > 0 ? var3 : 20)) * 1000L + 500L;
         }

         if (var5 > 0L) {
            synchronized (MsmGate.class) {
               blockedUntil = Math.max(blockedUntil, System.currentTimeMillis() + var5);
            }
         }
      }
   }

   static void afterObj(Object var0, String var1) {
      if (applies(var1) && var0 instanceof HttpResponse var2) {
         after(var2);
      }
   }
}
