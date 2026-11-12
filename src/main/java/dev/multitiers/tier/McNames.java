package dev.multitiers.tier;

import java.net.URI;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.SSLSession;

public final class McNames {
   private static final String MOJANG = "https://sessionserver.mojang.com/session/minecraft/profile/";
   private static final Map<UUID, String> NAMES = new ConcurrentHashMap<>();

   private McNames() {
   }

   public static void put(UUID var0, String var1) {
      if (var0 != null && var1 != null && !var1.isEmpty()) {
         NAMES.put(var0, var1);
      }
   }

   static HttpResponse<String> intercept(String var0) {
      try {
         if (var0 != null && var0.startsWith("https://sessionserver.mojang.com/session/minecraft/profile/")) {
            String var1 = var0.substring("https://sessionserver.mojang.com/session/minecraft/profile/".length());
            int var2 = var1.indexOf(63);
            if (var2 >= 0) {
               var1 = var1.substring(0, var2);
            }

            if (var1.length() != 32) {
               return null;
            } else {
               UUID var3 = UUID.fromString(
                  var1.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)", "$1-$2-$3-$4-$5")
               );
               String var4 = NAMES.get(var3);
               return var4 == null ? null : new McNames.Fake(URI.create(var0), "{\"id\":\"" + var1 + "\",\"name\":\"" + var4.replace("\"", "") + "\"}");
            }
         } else {
            return null;
         }
      } catch (Throwable var5) {
         return null;
      }
   }

   private record Fake(URI uri, String body) implements HttpResponse<String> {
      @Override
      public int statusCode() {
         return 200;
      }

      @Override
      public HttpRequest request() {
         return null;
      }

      @Override
      public Optional<HttpResponse<String>> previousResponse() {
         return Optional.empty();
      }

      @Override
      public HttpHeaders headers() {
         return HttpHeaders.of(Map.of(), (var0, var1) -> true);
      }

      @Override
      public Optional<SSLSession> sslSession() {
         return Optional.empty();
      }

      @Override
      public Version version() {
         return Version.HTTP_1_1;
      }
   }
}
