package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Constructor;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

final class MaceBoard {
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
   private static final String URL = "https://msm.macepvp.site/api/v1/rankings/overall?pageSize=100&page=";

   private MaceBoard() {
   }

   private static JsonObject page(int var0) throws Exception {
      for (int var1 = 0; var1 < 7; var1++) {
         MsmGate.beforeBlocking();
         if (var1 > 0) {
            Thread.sleep(600L * var1);
         }

         HttpRequest var2 = HttpRequest.newBuilder(URI.create("https://msm.macepvp.site/api/v1/rankings/overall?pageSize=100&page=" + var0))
            .header("User-Agent", "MultiTiers-MSM")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(15L))
            .GET()
            .build();
         HttpResponse var3 = CLIENT.send(var2, BodyHandlers.ofString());
         MsmGate.after(var3);
         if (var3.statusCode() == 200) {
            return JsonParser.parseString((String)var3.body()).getAsJsonObject();
         }

         if (var3.statusCode() != 429 && var3.statusCode() < 500) {
            throw new IllegalStateException("HTTP " + var3.statusCode());
         }
      }

      return null;
   }

   private static String id(JsonElement var0) {
      return var0 != null && var0.isJsonPrimitive() ? var0.getAsString().replace("-", "").toLowerCase(Locale.ROOT) : null;
   }

    static void load(Map<String, TierCache.Standing> var0) throws Exception {
      Constructor var1 = Class.forName("dev.multitiers.tier.TierCache$Standing").getDeclaredConstructor(int.class, int.class);
      var1.setAccessible(true);
      int var2 = 1;

      for (int var3 = 1; var3 <= var2 && var3 <= 80; var3++) {
         JsonObject var4 = page(var3);
         if (var4 == null) {
            if (var3 == 1) {
               throw new IllegalStateException("leaderboard unavailable");
            }
         } else {
            JsonElement var5 = var4.get("pagination");
            if (var5 != null && var5.isJsonObject() && var5.getAsJsonObject().has("pages")) {
               var2 = var5.getAsJsonObject().get("pages").getAsInt();
            }

            JsonElement var6 = var4.get("data");
            if (var6 != null && var6.isJsonArray()) {
               for (JsonElement var8 : (JsonArray)var6) {
                  JsonObject var9 = var8.getAsJsonObject();
                  JsonElement var10 = var9.get("position");
                  JsonElement var11 = var9.get("points");
                  if (var10 != null && var10.isJsonPrimitive()) {
                     int var12 = var10.getAsInt();
                     int var13 = var11 != null && var11.isJsonPrimitive() ? var11.getAsInt() : 0;
                     Object var14 = var1.newInstance(var12, var13);
                     String var15 = id(var9.get("minecraftUuid"));
                     String var16 = id(var9.get("playerId"));
                     if (var15 != null) {
                     var0.put(var15, (TierCache.Standing)var14);
                     }

                     if (var16 != null) {
                     var0.put(var16, (TierCache.Standing)var14);
                     }
                  }
               }

               Thread.sleep(60L);
            }
         }
      }
   }
}
