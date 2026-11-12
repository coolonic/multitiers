package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.multitiers.gui.TiersView;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Placement {
   private static final long TTL_MS = 300000L;
   private static final Map<String, Placement.Res> CACHE = new ConcurrentHashMap<>();
   private static final Map<String, Long> BUSY = new ConcurrentHashMap<>();
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "MultiTiers-Placement");
      var1.setDaemon(true);
      return var1;
   });
   private static final List<String> TIERS = List.of("LT5", "MT5", "HT5", "LT4", "MT4", "HT4", "LT3", "MT3", "HT3", "LT2", "MT2", "HT2", "LT1", "MT1", "HT1");

   private Placement() {
   }

   public static void reset() {
      CACHE.clear();
      BUSY.clear();
   }

   private static JsonObject get(String var0) throws Exception {
      for (int var1 = 0; var1 < 6; var1++) {
         Thread.sleep(var1 == 0 ? 120L : 700L * var1);
         HttpRequest var2 = HttpRequest.newBuilder(URI.create(var0))
            .header("User-Agent", "MultiTiers-Placement")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(15L))
            .GET()
            .build();
         HttpResponse var3 = CLIENT.send(var2, BodyHandlers.ofString());
         if (var3.statusCode() == 200) {
            return JsonParser.parseString((String)var3.body()).getAsJsonObject();
         }

         if (var3.statusCode() != 429) {
            throw new IllegalStateException("HTTP " + var3.statusCode());
         }
      }

      throw new IllegalStateException("rate limited");
   }

   private static long key(String var0, int var1) {
      return TIERS.indexOf(var0) * 100000L + var1;
   }

   static int hqRank(UUID var0, String var1, String var2, int var3) throws Exception {
      long var4 = key(var2, var3);
      if (TIERS.indexOf(var2) < 0) {
         return 0;
      } else {
         String var6 = "https://pvphq.com/api/v1/leaderboard/ranked/" + var1 + "?size=100&page=";
          HashMap<Integer, JsonObject> var7 = new HashMap<>();
         JsonObject var8 = get(var6 + "0");
         var7.put(0, var8);
         int var9 = var8.getAsJsonObject("page").get("totalPages").getAsInt();
         int var10 = 0;
         int var11 = Math.max(0, var9 - 1);

         while (var10 < var11) {
            int var12 = var10 + var11 >>> 1;
            JsonObject var13 = var7.computeIfAbsent(var12, var1x -> {
               try {
                  return get(var6 + var1x);
               } catch (Exception var3x) {
                  throw new RuntimeException(var3x);
               }
            });
            JsonArray var14 = var13.getAsJsonArray("entries");
            JsonObject var15 = var14.size() == 0 ? null : var14.get(var14.size() - 1).getAsJsonObject();
            long var16 = var15 == null ? Long.MIN_VALUE : key(var15.get("tier").getAsString(), var15.get("rating").getAsInt());
            if (var16 <= var4) {
               var11 = var12;
            } else {
               var10 = var12 + 1;
            }
         }

         String var19 = var0.toString();

         for (int var20 = var10; var20 < var9 && var20 < var10 + 12; var20++) {
            int var21 = var20;
            JsonObject var22 = var7.computeIfAbsent(var20, var2x -> {
               try {
                  return get(var6 + var21);
               } catch (Exception var4x) {
                  throw new RuntimeException(var4x);
               }
            });

            for (JsonElement var17 : var22.getAsJsonArray("entries")) {
               JsonObject var18 = var17.getAsJsonObject();
               if (var19.equalsIgnoreCase(var18.get("uuid").getAsString())) {
                  return var18.get("rank").getAsInt();
               }

               if (key(var18.get("tier").getAsString(), var18.get("rating").getAsInt()) < var4) {
                  return 0;
               }
            }
         }

         return 0;
      }
   }

   static int mcpvpRank(String var0, String var1) throws Exception {
      String var2 = "https://www.mcpvp.com/tiers/search?q="
         + URLEncoder.encode(var0, StandardCharsets.UTF_8)
         + "&kit="
         + URLEncoder.encode(var1, StandardCharsets.UTF_8)
         + "&include_retired=0";
      JsonObject var3 = get(var2);
      JsonElement var4 = var3.get("kitTiers");
      if (var4 != null && var4.isJsonObject()) {
         for (Entry var6 : var4.getAsJsonObject().entrySet()) {
            if (((JsonElement)var6.getValue()).isJsonArray()) {
               for (JsonElement var8 : ((JsonElement)var6.getValue()).getAsJsonArray()) {
                  JsonObject var9 = var8.getAsJsonObject();
                  JsonElement var10 = var9.get("name");
                  JsonElement var11 = var9.get("placement");
                  if (var10 != null && var11 != null && var11.isJsonPrimitive() && var10.getAsString().equalsIgnoreCase(var0)) {
                     return var11.getAsInt();
                  }
               }
            }
         }

         return 0;
      } else {
         return 0;
      }
   }

   public static void add(List<TiersView.Line> var0, String var1, TierList var2, TierList.Mode var3) {
      try {
         if (var2 != TierList.PVPHQ && var2 != TierList.MCPVP) {
            return;
         }

         String var4 = var1 != null && !var1.isEmpty() ? var1 : PvphqTr.lastName();
         if (var4 == null || var4.isEmpty()) {
            return;
         }

         String var5 = var2 == TierList.PVPHQ ? PointsX.mode(var3.id()) : var3.id();
         String var6 = var2.name() + "|" + var4.toLowerCase(Locale.ROOT) + "|" + var5;
         Placement.Res var7 = CACHE.get(var6);
         long var8 = System.currentTimeMillis();
         Long var10 = BUSY.get(var6);
         if ((var7 == null || var8 - var7.at() > 300000L) && (var10 == null || var8 - var10 > 30000L)) {
            BUSY.put(var6, var8);
            POOL.execute(() -> {
               try {
                  int var4x;
                  if (var2 != TierList.PVPHQ) {
                     var4x = mcpvpRank(var4, var5);
                  } else {
                     UUID var5x = PvphqTr.uuid(var4);
                     int var6x = PvphqTr.rating(var4, var5);
                     String var7x = PvphqTr.tier(var4, var5);
                     var4x = var5x != null && var6x > 0 ? hqRank(var5x, var5, var7x, var6x) : 0;
                  }

                  CACHE.put(var6, new Placement.Res(var4x, System.currentTimeMillis()));
               } catch (Throwable var11x) {
               } finally {
                  BUSY.remove(var6);
               }
            });
         }

         if (var7 != null && var7.rank() > 0) {
            var0.add(new TiersView.Line("Placement  #" + var7.rank(), -1, false));
         } else if (var7 == null) {
            var0.add(new TiersView.Line("Placement  ...", -7563866, false));
         }
      } catch (Throwable var11) {
      }
   }

   private record Res(int rank, long at) {
   }
}
