package dev.multitiers.tier;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Mace Submodes: how it identifies players, and its player search as a last resort for finding a name. */
public final class Msm {
   private static final String SEARCH_URL = "https://msm.macepvp.site/api/v1/players?search=";
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();

   private Msm() {
   }

   /** The id its API takes: no dashes for real accounts. */
   static String key(UUID uuid) {
      return uuid.version() == 4 ? uuid.toString().replace("-", "") : uuid.toString();
   }

   /** The form leaderboard entries are filed under. */
   static String standingKey(UUID uuid) {
      return uuid.toString().replace("-", "").toLowerCase(Locale.ROOT);
   }

   /** If the usual name services found nobody, try Mace Submodes, which also knows players Mojang doesn't. */
   static CompletableFuture<Optional<GameProfile>> fallback(CompletableFuture<Optional<GameProfile>> lookup, String name) {
      return lookup.handleAsync((found, error) -> {
         if (error == null && found != null && found.isPresent()) {
            McNames.put(found.get().id(), found.get().name());
            return found;
         }

         return find(name);
      });
   }

   private static Optional<GameProfile> find(String name) {
      try {
         String url = SEARCH_URL + URLEncoder.encode(name, StandardCharsets.UTF_8);
         HostGate.SHARED.await(url);
         HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "MultiTiers-MSM")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(10L))
            .GET()
            .build();
         HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
         HostGate.SHARED.report(url, response);
         if (response.statusCode() != 200) {
            return Optional.empty();
         }

         for (JsonElement element : JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("data")) {
            JsonObject player = element.getAsJsonObject();
            if (player.get("username").getAsString().equalsIgnoreCase(name)) {
               JsonElement minecraft = player.get("minecraftUuid");
               String id = minecraft != null && minecraft.isJsonPrimitive() ? minecraft.getAsString() : player.get("id").getAsString();
               return Optional.of(new GameProfile(uuid(id), player.get("username").getAsString()));
            }
         }
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      } catch (Exception e) {
         // unreachable or an unexpected answer: same as not found
      }

      return Optional.empty();
   }

   private static UUID uuid(String id) {
      return UUID.fromString(id.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)", "$1-$2-$3-$4-$5"));
   }
}
