package dev.multitiers.tier;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import dev.multitiers.MultiTiers;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;

final class NameResolver {
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4L)).followRedirects(Redirect.NORMAL).build();
   private static final Duration TIMEOUT = Duration.ofSeconds(6L);
   private static final ConcurrentHashMap<String, NameResolver.Cached> CACHE = new ConcurrentHashMap<>();
   private static final long CACHE_MS = 600000L;
   private static final AtomicLong SEQUENCE = new AtomicLong();

   private NameResolver() {
   }

   static CompletableFuture<Optional<GameProfile>> resolveLatest(String var0) {
      long var1 = SEQUENCE.incrementAndGet();
      CompletableFuture<Optional<GameProfile>> var3 = new CompletableFuture<>();
      resolve(var0).whenComplete((var3x, var4) -> {
         if (var1 == SEQUENCE.get()) {
            if (var4 != null) {
               var3.completeExceptionally(var4);
            } else {
               var3.complete(var3x);
            }
         }
      });
      return var3;
   }

   static CompletableFuture<Optional<GameProfile>> resolve(String var0) {
      String var1 = var0.toLowerCase(Locale.ROOT);
      NameResolver.Cached var2 = CACHE.get(var1);
      return var2 != null && System.currentTimeMillis() < var2.expiresAt()
         ? CompletableFuture.completedFuture(Optional.of(var2.profile()))
         : resolveUncached(var0).thenApply(var1x -> {
            var1x.ifPresent(var1xx -> CACHE.put(var1, new NameResolver.Cached(var1xx, System.currentTimeMillis() + 600000L)));
            return var1x;
         });
   }

   private static CompletableFuture<Optional<GameProfile>> resolveUncached(String var0) {
      String var1 = URLEncoder.encode(var0, StandardCharsets.UTF_8);
      List<Supplier<CompletableFuture<Optional<GameProfile>>>> var2 = List.of(
         () -> query("https://api.mojang.com/users/profiles/minecraft/" + var1, var0xx -> profile(var0xx, "id", "name")),
         () -> query("https://playerdb.co/api/player/minecraft/" + var1, NameResolver::playerDb)
      );
      List<Supplier<CompletableFuture<Optional<GameProfile>>>> var3 = List.of(
         () -> CompletableFuture.<Optional<GameProfile>>supplyAsync(() -> local(var0)).completeOnTimeout(Optional.empty(), 10L, TimeUnit.SECONDS),
         () -> query("https://mctiers.net/api/search_profile/" + var1, var0xx -> profile(var0xx, "uuid", "name")),
         () -> query("https://pvptiers.com/api/search_profile/" + var1, var0xx -> profile(var0xx, "uuid", "name"))
      );
      return firstMatch(var0, var2)
         .thenCompose(var2x -> var2x.isPresent() ? CompletableFuture.completedFuture((Optional<GameProfile>)var2x) : firstMatch(var0, var3));
   }

   static CompletableFuture<Optional<GameProfile>> firstMatch(String var0, List<Supplier<CompletableFuture<Optional<GameProfile>>>> var1) {
       CompletableFuture<Optional<GameProfile>> var2 = new CompletableFuture<>();
      AtomicInteger var3 = new AtomicInteger(var1.size());

       for (Supplier<CompletableFuture<Optional<GameProfile>>> var5 : var1) {
          var5.get().whenComplete((var3x, var4) -> {
            if (var4 == null && var3x != null && var3x.isPresent() && ((GameProfile)var3x.get()).name().equalsIgnoreCase(var0)) {
               var2.complete(var3x);
            } else if (var3.decrementAndGet() == 0) {
               var2.complete(Optional.empty());
            }
         });
      }

      return var2;
   }

   private static Optional<GameProfile> local(String var0) {
      try {
         return Minecraft.getInstance().services().profileResolver().fetchByName(var0);
      } catch (Exception var2) {
             return Optional.<GameProfile>empty();
      }
   }

   private static CompletableFuture<Optional<GameProfile>> query(String var0, Function<JsonObject, Optional<GameProfile>> var1) {
      HttpRequest var2 = HttpRequest.newBuilder(URI.create(var0))
         .header("User-Agent", "MultiTiers/" + MultiTiers.VERSION)
         .header("Accept", "application/json")
         .timeout(TIMEOUT)
         .GET()
         .build();
      return CLIENT.sendAsync(var2, BodyHandlers.ofString()).thenApply(var1x -> {
          if (var1x.statusCode() != 200) {
             return Optional.<GameProfile>empty();
         } else {
            JsonElement var2x = JsonParser.parseString(var1x.body());
             return var2x.isJsonObject() ? var1.apply(var2x.getAsJsonObject()) : Optional.<GameProfile>empty();
         }
       }).exceptionally(var1x -> {
          MultiTiers.LOGGER.debug("Name lookup via {} failed", var0, var1x);
          return Optional.<GameProfile>empty();
      });
   }

   private static Optional<GameProfile> playerDb(JsonObject var0) {
      if (var0.has("data") && var0.get("data").isJsonObject()) {
         JsonObject var1 = var0.getAsJsonObject("data");
         return var1.has("player") && var1.get("player").isJsonObject() ? profile(var1.getAsJsonObject("player"), "id", "username") : Optional.empty();
      } else {
         return Optional.empty();
      }
   }

   private static Optional<GameProfile> profile(JsonObject var0, String var1, String var2) {
      if (var0.has(var1) && var0.has(var2) && !var0.get(var1).isJsonNull() && !var0.get(var2).isJsonNull()) {
         UUID var3 = parseUuid(var0.get(var1).getAsString());
         return var3 == null ? Optional.empty() : Optional.of(new GameProfile(var3, var0.get(var2).getAsString()));
      } else {
         return Optional.empty();
      }
   }

   private static UUID parseUuid(String var0) {
      String var1 = var0.replace("-", "");
      if (var1.length() != 32) {
         return null;
      } else {
         try {
            return new UUID(Long.parseUnsignedLong(var1.substring(0, 16), 16), Long.parseUnsignedLong(var1.substring(16), 16));
         } catch (NumberFormatException var3) {
            return null;
         }
      }
   }

   private record Cached(GameProfile profile, long expiresAt) {
   }
}
