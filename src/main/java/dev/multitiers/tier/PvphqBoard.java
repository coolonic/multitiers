package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.multitiers.MultiTiers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class PvphqBoard {
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6L)).followRedirects(Redirect.NORMAL).build();
   private static final String[] LIST_KEYS = new String[]{"entries", "players", "data", "results", "content", "items", "leaderboard", "rows"};

   private PvphqBoard() {
   }

   static void load(Map<String, TierCache.Standing> var0) throws Exception {
      Exception var1 = null;

      for (int var5 : new int[]{100, 50, 25}) {
         try {
            HashMap var6 = new HashMap();
            if (everything(var6, var5)) {
               var0.putAll(var6);
               return;
            }
         } catch (Exception var7) {
            var1 = var7;
         }
      }

      if (var1 != null) {
         throw var1;
      }
   }

   private static boolean everything(Map<String, TierCache.Standing> var0, int var1) throws Exception {
      JsonElement var2 = fetch(0, var1);
      parse(var2, 0, var1, var0);
      int var3 = 1;
      JsonElement var4 = var2.isJsonObject() ? var2.getAsJsonObject().get("page") : null;
      if (var4 != null && var4.isJsonObject() && var4.getAsJsonObject().get("totalPages") != null) {
         var3 = var4.getAsJsonObject().get("totalPages").getAsInt();
      } else if (hasNext(var2) != Boolean.FALSE) {
         var3 = 250;
      }

      var3 = Math.min(var3, 400);
      if (var3 > 1) {
         ExecutorService var5 = Executors.newFixedThreadPool(6, var0x -> {
            Thread var1x = new Thread(var0x, "MultiTiers-PvPHQ");
            var1x.setDaemon(true);
            return var1x;
         });

         try {
             ArrayList<Future<Map<String, TierCache.Standing>>> var6 = new ArrayList<>();

            for (int var7 = 1; var7 < var3; var7++) {
               int var8 = var7;
               var6.add(var5.submit(() -> {
                  HashMap var2x = new HashMap();
                  parse(fetch(var8, var1), var8, var1, var2x);
                  return var2x;
               }));
            }

             for (Future<Map<String, TierCache.Standing>> var14 : var6) {
               var0.putAll((Map)var14.get());
            }
         } finally {
            var5.shutdownNow();
         }
      }

      return !var0.isEmpty();
   }

   private static JsonElement fetch(int var0, int var1) throws Exception {
      String var2 = "https://pvphq.com/api/v1/leaderboard/ranked/overall?page=" + var0 + "&size=" + var1;
      HttpRequest var3 = HttpRequest.newBuilder(URI.create(var2))
         .header("User-Agent", "MultiTiers/" + MultiTiers.VERSION)
         .header("Accept", "application/json")
         .timeout(Duration.ofSeconds(15L))
         .GET()
         .build();
      HttpResponse var4 = CLIENT.send(var3, BodyHandlers.ofString());
      if (var4.statusCode() != 200) {
         throw new IllegalStateException("HTTP " + var4.statusCode());
      } else {
         return JsonParser.parseString((String)var4.body());
      }
   }

   private static void parse(JsonElement var0, int var1, int var2, Map<String, TierCache.Standing> var3) {
      JsonArray var4 = findList(var0);
      if (var4 != null) {
         int var5 = 0;

         for (JsonElement var7 : var4) {
            var5++;
            if (var7.isJsonObject()) {
               JsonObject var8 = var7.getAsJsonObject();
               if (!truthy(var8.get("unranked"))) {
                  String var9 = uuid(var8);
                  if (var9 != null) {
                     int var10 = intOf(var8, 0, "points", "score", "rating", "elo");
                     int var11 = intOf(var8, var1 * var2 + var5, "rank", "position", "placement");
                     var3.put(var9, new TierCache.Standing(var11, var10));
                  }
               }
            }
         }
      }
   }

   private static JsonArray findList(JsonElement var0) {
      if (var0 == null) {
         return null;
      } else if (var0.isJsonArray()) {
         return var0.getAsJsonArray();
      } else if (!var0.isJsonObject()) {
         return null;
      } else {
         JsonObject var1 = var0.getAsJsonObject();

         for (String var5 : LIST_KEYS) {
            JsonElement var6 = var1.get(var5);
            if (var6 != null) {
               if (var6.isJsonArray()) {
                  return var6.getAsJsonArray();
               }

               if (var6.isJsonObject()) {
                  JsonArray var7 = findList(var6);
                  if (var7 != null) {
                     return var7;
                  }
               }
            }
         }

         return null;
      }
   }

   private static Boolean hasNext(JsonElement var0) {
      if (var0 != null && var0.isJsonObject()) {
         JsonObject var1 = var0.getAsJsonObject();

         for (String var5 : new String[]{"hasNext", "hasMore", "has_next"}) {
            if (var1.get(var5) != null && var1.get(var5).isJsonPrimitive()) {
               return var1.get(var5).getAsBoolean();
            }
         }

         for (String var11 : new String[]{"page", "pagination", "meta"}) {
            JsonElement var6 = var1.get(var11);
            if (var6 != null && var6.isJsonObject()) {
               Boolean var7 = hasNext(var6);
               if (var7 != null) {
                  return var7;
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static String uuid(JsonObject var0) {
      for (String var4 : new String[]{"uuid", "minecraftUuid", "id"}) {
         JsonElement var5 = var0.get(var4);
         if (var5 != null && var5.isJsonPrimitive() && var5.getAsString().replace("-", "").length() == 32) {
            return clean(var5.getAsString());
         }
      }

      for (String var10 : new String[]{"player", "user"}) {
         JsonElement var11 = var0.get(var10);
         if (var11 != null && var11.isJsonObject()) {
            String var6 = uuid(var11.getAsJsonObject());
            if (var6 != null) {
               return var6;
            }
         }
      }

      return null;
   }

   private static String clean(String var0) {
      return var0.replace("-", "").toLowerCase(Locale.ROOT);
   }

   private static boolean truthy(JsonElement var0) {
      return var0 != null && var0.isJsonPrimitive() && var0.getAsJsonPrimitive().isBoolean() && var0.getAsBoolean();
   }

   private static int intOf(JsonObject var0, int var1, String... var2) {
      for (String var6 : var2) {
         JsonElement var7 = var0.get(var6);
         if (var7 != null && var7.isJsonPrimitive() && var7.getAsJsonPrimitive().isNumber()) {
            return (int)Math.round(var7.getAsDouble());
         }
      }

      return var1;
   }
}
