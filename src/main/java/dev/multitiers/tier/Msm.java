package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class Msm {
   private static final String BASE = "https://msm.macepvp.site/api/v1/players/";
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
   private static final Map<UUID, Msm.Key> KEYS = new ConcurrentHashMap<>();

   private Msm() {
   }

   public static String standingKey(UUID var0) {
      String var1 = var0.toString().replace("-", "").toLowerCase(Locale.ROOT);
      Msm.Key var2 = KEYS.get(var0);
      return var2 != null && !var2.key().equals(var0.toString().replace("-", "")) ? var2.key().replace("-", "").toLowerCase(Locale.ROOT) : var1;
   }

   public static void reset() {
      KEYS.clear();
   }

   private static HttpResponse<String> get(String var0) throws Exception {
      HttpRequest var1 = HttpRequest.newBuilder(URI.create(var0))
         .header("User-Agent", "MultiTiers-MSM")
         .header("Accept", "application/json")
         .timeout(Duration.ofSeconds(10L))
         .GET()
         .build();
      MsmGate.before(var0);
      HttpResponse var2 = CLIENT.send(var1, BodyHandlers.ofString());
      if (var0.contains("msm.macepvp.site")) {
         MsmGate.after(var2);
      }

      return var2;
   }

   static JsonObject findByName(String var0) {
      try {
         HttpResponse var1 = get("https://msm.macepvp.site/api/v1/players?search=" + URLEncoder.encode(var0, StandardCharsets.UTF_8));
         if (var1.statusCode() != 200) {
            return null;
         }

         JsonElement var2 = JsonParser.parseString((String)var1.body()).getAsJsonObject().get("data");
         if (var2 == null || !var2.isJsonArray()) {
            return null;
         }

         for (JsonElement var4 : (JsonArray)var2) {
            JsonObject var5 = var4.getAsJsonObject();
            JsonElement var6 = var5.get("username");
            if (var6 != null && var6.isJsonPrimitive() && var6.getAsString().equalsIgnoreCase(var0)) {
               return var5;
            }
         }
      } catch (Throwable var7) {
      }

      return null;
   }

   private static String mojangName(String var0) {
      try {
         HttpResponse var1 = get("https://sessionserver.mojang.com/session/minecraft/profile/" + var0);
         if (var1.statusCode() != 200) {
            return null;
         } else {
            JsonElement var2 = JsonParser.parseString((String)var1.body()).getAsJsonObject().get("name");
            return var2 != null && var2.isJsonPrimitive() ? var2.getAsString() : null;
         }
      } catch (Throwable var3) {
         return null;
      }
   }

   public static String key(UUID var0) {
      if (var0.version() != 4) {
         return var0.toString();
      } else {
         Msm.Key var1 = KEYS.get(var0);
         return var1 != null ? var1.key() : var0.toString().replace("-", "");
      }
   }

   private static Object find(String var0) {
      JsonObject var1 = findByName(var0);
      if (var1 != null && var1.has("id")) {
         try {
            JsonElement var3 = var1.get("minecraftUuid");
            UUID var2;
            if (var3 != null && var3.isJsonPrimitive()) {
               String var4 = var3.getAsString();
               var2 = UUID.fromString(var4.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)", "$1-$2-$3-$4-$5"));
            } else {
               var2 = UUID.fromString(var1.get("id").getAsString());
            }

            Class var7 = Class.forName("com.mojang.authlib.GameProfile");
            Object var5 = var7.getConstructor(UUID.class, String.class).newInstance(var2, var1.get("username").getAsString());
            return Optional.of(var5);
         } catch (Throwable var6) {
            return Optional.empty();
         }
      } else {
         return Optional.empty();
      }
   }

   public static CompletableFuture fallback(CompletableFuture var0, String var1) {
      return var0.handleAsync((var1x, var2) -> {
         if (var2 == null && var1x instanceof Optional var3 && var3.isPresent()) {
            try {
               Object var4 = var3.get();
               McNames.put((UUID)var4.getClass().getMethod("id").invoke(var4), (String)var4.getClass().getMethod("name").invoke(var4));
            } catch (Throwable var5) {
            }

            return var1x;
         } else {
            return find(var1);
         }
      });
   }

   private record Key(String key, long at) {
   }
}
