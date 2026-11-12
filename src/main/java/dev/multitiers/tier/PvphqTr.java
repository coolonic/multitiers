package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.multitiers.gui.TiersView;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PvphqTr {
   private static final long REFRESH_MS = 300000L;
   private static final Map<String, PvphqTr.Info> INFO = new ConcurrentHashMap<>();
   private static final Map<String, UUID> UUIDS = new ConcurrentHashMap<>();
   private static final Map<String, Long> LAST = new ConcurrentHashMap<>();
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "MultiTiers-PvPHQ-TR");
      var1.setDaemon(true);
      return var1;
   });
   private static volatile String lastName = "";

   private PvphqTr() {
   }

   private static int num(JsonObject var0, String var1) {
      JsonElement var2 = var0.get(var1);
      return var2 != null && var2.isJsonPrimitive() ? var2.getAsInt() : 0;
   }

   private static boolean bool(JsonObject var0, String var1) {
      JsonElement var2 = var0.get(var1);
      return var2 != null && var2.isJsonPrimitive() && var2.getAsBoolean();
   }

   private static String str(JsonObject var0, String var1) {
      JsonElement var2 = var0.get(var1);
      return var2 != null && var2.isJsonPrimitive() ? var2.getAsString() : "";
   }

   public static void record(UUID var0, JsonObject var1) {
      try {
         String var2 = str(var1, "name").toLowerCase(Locale.ROOT);
         if (var2.isEmpty()) {
            return;
         }

         UUIDS.put(var2, var0);
         lastName = var2;
         LAST.put(var2, System.currentTimeMillis());
         JsonElement var3 = var1.get("ranked");
         if (var3 == null || !var3.isJsonArray()) {
            return;
         }

         JsonArray var4 = var3.getAsJsonArray();
         long var5 = System.currentTimeMillis();

         for (JsonElement var8 : var4) {
            if (var8.isJsonObject()) {
               JsonObject var9 = var8.getAsJsonObject();
               String var10 = PointsX.mode(str(var9, "gametype").toLowerCase(Locale.ROOT));
               INFO.put(
                  var2 + "|" + var10,
                  new PvphqTr.Info(
                     num(var9, "rating"),
                     str(var9, "tier"),
                     str(var9, "nextTier"),
                     num(var9, "tierProgress"),
                     num(var9, "trTarget"),
                     bool(var9, "hasTr"),
                     bool(var9, "recalibrating"),
                     num(var9, "recalGames"),
                     num(var9, "recalTarget"),
                     bool(var9, "inactive"),
                     var5
                  )
               );
            }
         }
      } catch (RuntimeException var11) {
      }
   }

   private static void refresh(String var0) {
      UUID var1 = UUIDS.get(var0);
      if (var1 != null) {
         long var2 = System.currentTimeMillis();
         Long var4 = LAST.get(var0);
         if (var4 == null || var2 - var4 >= 300000L) {
            LAST.put(var0, var2 + 30000L);
            POOL.execute(
               () -> {
                  try {
                     HttpRequest var2x = HttpRequest.newBuilder(URI.create("https://pvphq.com/api/v1/players/" + var1))
                        .header("User-Agent", "MultiTiers-PvPHQ")
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(15L))
                        .GET()
                        .build();
                     HttpResponse var3 = CLIENT.send(var2x, BodyHandlers.ofString());
                     if (var3.statusCode() == 200) {
                        JsonElement var4x = JsonParser.parseString((String)var3.body());
                        if (var4x.isJsonObject()) {
                           record(var1, var4x.getAsJsonObject());
                        }
                     } else {
                        LAST.put(var0, System.currentTimeMillis() + (var3.statusCode() == 429 ? 20000 : 0));
                     }
                  } catch (Throwable var5) {
                     LAST.put(var0, System.currentTimeMillis());
                  }
               }
            );
         }
      }
   }

   public static void reset() {
      INFO.clear();
      LAST.clear();
   }

   static UUID uuid(String var0) {
      return UUIDS.get(var0.toLowerCase(Locale.ROOT));
   }

   static int rating(String var0, String var1) {
      PvphqTr.Info var2 = INFO.get(var0.toLowerCase(Locale.ROOT) + "|" + var1);
      return var2 == null ? 0 : var2.rating();
   }

   static String tier(String var0, String var1) {
      PvphqTr.Info var2 = INFO.get(var0.toLowerCase(Locale.ROOT) + "|" + var1);
      return var2 == null ? "" : var2.tier();
   }

   static String lastName() {
      return lastName;
   }

   public static void addLines(List<TiersView.Line> var0, String var1, TierList var2, TierList.Mode var3) {
      Placement.add(var0, var1, var2, var3);

      try {
         if (var2 != TierList.PVPHQ) {
            return;
         }

         String var4 = (var1 != null && !var1.isEmpty() ? var1 : lastName).toLowerCase(Locale.ROOT);
         refresh(var4);
         PvphqTr.Info var5 = INFO.get(var4 + "|" + var3.id());
         if (var5 == null) {
            return;
         }

         int var6 = -7563866;
         if (var5.recal()) {
            var0.add(new TiersView.Line("Recalibrating " + var5.recalGames() + "/" + var5.recalTarget(), var6, false));
         } else {
            if (!var5.hasTr() || var5.target() <= 0) {
               return;
            }

            int var7 = Math.round(var5.progress() * 100.0F / var5.target());
            String var8 = var5.next().isEmpty() ? "" : "  •  next " + var5.next();
            var0.add(new TiersView.Line("TR " + var5.progress() + "/" + var5.target() + "  •  " + var7 + "%" + var8, -1, false));
         }

         long var10 = Math.max(0L, (System.currentTimeMillis() - var5.at()) / 1000L);
         var0.add(new TiersView.Line("Live • updated " + var10 + "s ago", var6, false));
      } catch (Throwable var9) {
      }
   }

   private record Info(
      int rating, String tier, String next, int progress, int target, boolean hasTr, boolean recal, int recalGames, int recalTarget, boolean inactive, long at
   ) {
   }
}
