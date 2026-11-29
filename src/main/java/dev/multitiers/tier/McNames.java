package dev.multitiers.tier;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.SSLSession;

/**
 * Remembers the names the game already knows, and answers Mojang's "who is this id?" from them. MCPVP can only be
 * searched by name, and Mojang limits how often that question may be asked.
 */
public final class McNames {
   private static final String PROFILE_URL = "https://sessionserver.mojang.com/session/minecraft/profile/";
   private static final Map<UUID, String> NAMES = new ConcurrentHashMap<>();

   private McNames() {
   }

   public static void put(UUID uuid, String name) {
      if (uuid != null && name != null && !name.isEmpty()) {
         NAMES.put(uuid, name);
      }
   }

   /** A stand-in response if this is a profile request we can answer ourselves, otherwise null. */
   static HttpResponse<String> intercept(String url) {
      if (!url.startsWith(PROFILE_URL)) {
         return null;
      }

      String id = url.substring(PROFILE_URL.length());
      if (!id.matches("\\p{XDigit}{32}")) {
         return null;
      }

      String name = NAMES.get(
         UUID.fromString(id.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)", "$1-$2-$3-$4-$5"))
      );
      return name == null ? null : new McNames.Known(URI.create(url), "{\"id\":\"" + id + "\",\"name\":\"" + name.replace("\"", "") + "\"}");
   }

   private record Known(URI uri, String body) implements HttpResponse<String> {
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
         return HttpHeaders.of(Map.of(), (name, value) -> true);
      }

      @Override
      public Optional<SSLSession> sslSession() {
         return Optional.empty();
      }

      @Override
      public HttpClient.Version version() {
         return HttpClient.Version.HTTP_1_1;
      }
   }
}
