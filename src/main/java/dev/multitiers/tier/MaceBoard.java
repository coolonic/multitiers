package dev.multitiers.tier;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

/** The Mace Submodes overall leaderboard: the only place its points and placements are published. */
final class MaceBoard {
   private static final String PAGE_URL = "https://msm.macepvp.site/api/v1/rankings/overall?pageSize=100&page=";
   private static final int MAX_PAGES = 80;
   private static final int ATTEMPTS = 4;
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();

   private MaceBoard() {
   }

   /** Fills {@code out} with standings by undashed Minecraft id, and by the site's own player id. */
   static void load(Map<String, TierCache.Standing> out) throws Exception {
      int pages = 1;

      for (int number = 1; number <= pages && number <= MAX_PAGES; number++) {
         JsonObject page = page(number);
         if (page == null) {
            if (number == 1) {
               throw new IllegalStateException("leaderboard unavailable");
            }

            continue;
         }

         if (page.get("pagination") instanceof JsonObject pagination && pagination.has("pages")) {
            pages = pagination.get("pages").getAsInt();
         }

         for (JsonElement element : page.getAsJsonArray("data")) {
            JsonObject entry = element.getAsJsonObject();
            if (!entry.has("position")) {
               continue;
            }

            TierCache.Standing standing = new TierCache.Standing(
               entry.get("position").getAsInt(), entry.has("points") ? entry.get("points").getAsInt() : 0
            );
            put(out, entry.get("minecraftUuid"), standing);
            put(out, entry.get("playerId"), standing);
         }
      }
   }

   private static void put(Map<String, TierCache.Standing> out, JsonElement id, TierCache.Standing standing) {
      if (id != null && id.isJsonPrimitive()) {
         out.put(id.getAsString().replace("-", "").toLowerCase(Locale.ROOT), standing);
      }
   }

   /** Null if the page still fails after a few tries. */
   private static JsonObject page(int number) throws Exception {
      String url = PAGE_URL + number;

      for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
         // a background crawl of many pages: sit out a ban instead of giving up half way
         HostGate.SHARED.awaitPatiently(url);
         HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "MultiTiers-MSM")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(15L))
            .GET()
            .build();
         HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
         HostGate.SHARED.report(url, response);
         if (response.statusCode() == 200) {
            return JsonParser.parseString(response.body()).getAsJsonObject();
         }

         if (response.statusCode() != 429 && response.statusCode() < 500) {
            throw new IllegalStateException("HTTP " + response.statusCode());
         }
      }

      return null;
   }
}
