package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PvphqRank {
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final String URL = "https://pvphq.com/api/v1/leaderboard/ranked/overall?page=%d&size=100";
   private static final long RANK_TTL_MS = 300000L;
   private static final Map<UUID, PvphqRank.Cached> RANKS = new ConcurrentHashMap<>();
   private static final Set<UUID> PENDING = ConcurrentHashMap.newKeySet();
   private static final ExecutorService EX = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "MultiTiers-PvPHQ-Rank");
      var1.setDaemon(true);
      return var1;
   });

   private PvphqRank() {
   }

   private static JsonObject page(Map<Integer, JsonObject> var0, int var1) throws Exception {
      JsonObject var2 = (JsonObject)var0.get(var1);
      if (var2 != null) {
         return var2;
      } else {
         for (int var3 = 0; var3 < 6; var3++) {
            Thread.sleep(var3 == 0 ? 120L : 700L * var3);
            HttpRequest var4 = HttpRequest.newBuilder(URI.create(String.format("https://pvphq.com/api/v1/leaderboard/ranked/overall?page=%d&size=100", var1)))
               .header("User-Agent", "MultiTiers-PvPHQ")
               .header("Accept", "application/json")
               .timeout(Duration.ofSeconds(15L))
               .GET()
               .build();
            HttpResponse var5 = CLIENT.send(var4, BodyHandlers.ofString());
            if (var5.statusCode() == 200) {
               JsonObject var6 = JsonParser.parseString((String)var5.body()).getAsJsonObject();
               var0.put(var1, var6);
               return var6;
            }

            if (var5.statusCode() != 429) {
               throw new IllegalStateException("HTTP " + var5.statusCode());
            }
         }

         throw new IllegalStateException("rate limited");
      }
   }

   private static JsonArray entries(JsonObject var0) {
      return var0.getAsJsonArray("entries");
   }

   private static int lastPoints(JsonObject var0) {
      JsonArray var1 = entries(var0);
      return var1.size() == 0 ? Integer.MIN_VALUE : var1.get(var1.size() - 1).getAsJsonObject().get("points").getAsInt();
   }

   public static int points(JsonObject var0, List<Ranking> var1, TierList var2) {
      try {
         JsonElement var3 = var0.get("overall");
         if (var3 != null && var3.isJsonObject() && var3.getAsJsonObject().has("points")) {
            return var3.getAsJsonObject().get("points").getAsInt();
         }
      } catch (RuntimeException var4) {
      }

      return PointsX.total(var1, var2);
   }

   public static int rank(UUID var0, int var1) {
      try {
         HashMap var2 = new HashMap();
         JsonObject var3 = page(var2, 0);
         int var4 = var3.getAsJsonObject("page").get("totalPages").getAsInt();
         int var5 = 0;
         int var6 = Math.max(0, var4 - 1);

         while (var5 < var6) {
            int var7 = var5 + var6 >>> 1;
            if (lastPoints(page(var2, var7)) <= var1) {
               var6 = var7;
            } else {
               var5 = var7 + 1;
            }
         }

         String var13 = var0.toString();

         for (int var8 = var5; var8 < var4 && var8 < var5 + 40; var8++) {
            for (JsonElement var10 : entries(page(var2, var8))) {
               JsonObject var11 = var10.getAsJsonObject();
               if (var13.equalsIgnoreCase(var11.get("uuid").getAsString())) {
                  return var11.get("rank").getAsInt();
               }

               if (var11.get("points").getAsInt() < var1) {
                  return 0;
               }
            }
         }
      } catch (Throwable var12) {
      }

      return 0;
   }

   public static void reset() {
      RANKS.clear();
   }

   public static TierProfile apply(UUID var0, TierList var1, TierProfile var2) {
      PvphqRank.Cached var3 = RANKS.get(var0);
      long var4 = System.currentTimeMillis();
      if ((var3 == null || var4 - var3.at() > 300000L) && PENDING.add(var0)) {
         int var6 = var2.points();
         EX.execute(() -> {
            try {
               int var2x = rank(var0, var6);
               PvphqRank.Cached var3x = RANKS.put(var0, new PvphqRank.Cached(var2x, System.currentTimeMillis()));
               if (var2x > 0 && (var3x == null || var3x.rank() != var2x)) {
                  invalidate(var0);
               }
            } finally {
               PENDING.remove(var0);
            }
         });
      }

      return var3 != null && var3.rank() > 0 ? new TierProfile(var2.list(), var2.name(), var2.region(), var2.points(), var3.rank(), var2.rankings()) : var2;
   }

   private static void invalidate(UUID var0) {
      try {
         Field var1 = TierCache.class.getDeclaredField("PROFILES");
         var1.setAccessible(true);
         Map var2 = (Map)var1.get(null);
         Map var3 = (Map)var2.get(var0);
         if (var3 != null) {
            var3.remove(TierList.PVPHQ);
         }
      } catch (Throwable var4) {
      }
   }

   private record Cached(int rank, long at) {
   }
}
