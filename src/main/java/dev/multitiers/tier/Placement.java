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
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A player's placement in a single kit, looked up when you hover it. Only PVPHQ and MCPVP have these. */
public final class Placement {
   private static final long TTL_MS = 1800000L;
   private static final long RETRY_MS = 30000L;
   /** Players on the same rating can spill over a few pages. */
   private static final int MAX_TIED_PAGES = 12;
   /** Worst to best, as PVPHQ's boards are ordered by tier and then rating. */
   private static final List<String> TIERS = List.of(
      "LT5", "MT5", "HT5", "LT4", "MT4", "HT4", "LT3", "MT3", "HT3", "LT2", "MT2", "HT2", "LT1", "MT1", "HT1"
   );
   private static final Map<String, Placement.Result> CACHE = new ConcurrentHashMap<>();
   private static final Map<String, Long> BUSY = new ConcurrentHashMap<>();
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(task -> {
      Thread t = new Thread(task, "MultiTiers-Placement");
      t.setDaemon(true);
      return t;
   });

   private record Result(int rank, long at) {
   }

   private Placement() {
   }

   public static void reset() {
      CACHE.clear();
      BUSY.clear();
   }

   /** Adds the placement line to a tooltip, starting the lookup if there's no recent answer. */
   static void add(List<TiersView.Line> lines, String player, TierList list, TierList.Mode mode) {
      if (list != TierList.PVPHQ && list != TierList.MCPVP) {
         return;
      }

      String name = player != null && !player.isEmpty() ? player : PvphqTr.lastName();
      if (name.isEmpty()) {
         return;
      }

      String kit = list == TierList.PVPHQ ? PointsX.mode(mode.id()) : mode.id();
      String key = list.name() + "|" + name.toLowerCase(Locale.ROOT) + "|" + kit;
      Placement.Result result = CACHE.get(key);
      long now = System.currentTimeMillis();
      Long started = BUSY.get(key);
      if ((result == null || now - result.at() > TTL_MS) && (started == null || now - started > RETRY_MS)) {
         BUSY.put(key, now);
         QUEUE.execute(() -> {
            try {
               CACHE.put(key, new Placement.Result(list == TierList.PVPHQ ? hqRank(name, kit) : mcpvpRank(name, kit), System.currentTimeMillis()));
               BUSY.remove(key);
            } catch (InterruptedException e) {
               Thread.currentThread().interrupt();
            } catch (Exception e) {
               // leave the BUSY mark so this is retried after a pause, not on the next frame
            }
         });
      }

      if (result == null) {
         lines.add(new TiersView.Line("Placement  ...", -7563866, false));
      } else if (result.rank() > 0) {
         lines.add(new TiersView.Line("Placement  #" + result.rank(), -1, false));
      }
   }

   /** Binary search of the kit's board for this tier and rating; 0 if not on it. */
   private static int hqRank(String name, String kit) throws Exception {
      UUID uuid = PvphqTr.uuid(name);
      int rating = PvphqTr.rating(name, kit);
      String tier = PvphqTr.tier(name, kit);
      if (uuid == null || rating <= 0 || !TIERS.contains(tier)) {
         return 0;
      }

      String url = "https://pvphq.com/api/v1/leaderboard/ranked/" + kit + "?size=100&page=";
      long wanted = order(tier, rating);
      Map<Integer, JsonObject> pages = new HashMap<>();
      int total = page(pages, url, 0).getAsJsonObject("page").get("totalPages").getAsInt();
      int low = 0;
      int high = Math.max(0, total - 1);

      while (low < high) {
         int mid = low + high >>> 1;
         JsonArray entries = page(pages, url, mid).getAsJsonArray("entries");
         if (entries.isEmpty() || order(entries.get(entries.size() - 1).getAsJsonObject()) <= wanted) {
            high = mid;
         } else {
            low = mid + 1;
         }
      }

      for (int i = low; i < total && i < low + MAX_TIED_PAGES; i++) {
         for (JsonElement element : page(pages, url, i).getAsJsonArray("entries")) {
            JsonObject entry = element.getAsJsonObject();
            if (uuid.toString().equalsIgnoreCase(entry.get("uuid").getAsString())) {
               return entry.get("rank").getAsInt();
            }

            if (order(entry) < wanted) {
               return 0;
            }
         }
      }

      return 0;
   }

   private static long order(JsonObject entry) {
      return order(entry.get("tier").getAsString(), entry.get("rating").getAsInt());
   }

   private static long order(String tier, int rating) {
      return TIERS.indexOf(tier) * 100000L + rating;
   }

   private static int mcpvpRank(String name, String kit) throws Exception {
      JsonObject response = get(
         "https://www.mcpvp.com/tiers/search?q=" + URLEncoder.encode(name, StandardCharsets.UTF_8) + "&kit="
            + URLEncoder.encode(kit, StandardCharsets.UTF_8) + "&include_retired=0"
      );
      if (response.get("kitTiers") instanceof JsonObject tiers) {
         for (Map.Entry<String, JsonElement> tier : tiers.entrySet()) {
            if (tier.getValue() instanceof JsonArray players) {
               for (JsonElement element : players) {
                  JsonObject player = element.getAsJsonObject();
                  if (player.has("name") && player.has("placement") && player.get("name").getAsString().equalsIgnoreCase(name)) {
                     return player.get("placement").getAsInt();
                  }
               }
            }
         }
      }

      return 0;
   }

   private static JsonObject page(Map<Integer, JsonObject> pages, String url, int index) throws Exception {
      JsonObject page = pages.get(index);
      if (page == null) {
         page = get(url + index);
         pages.put(index, page);
      }

      return page;
   }

   private static JsonObject get(String url) throws Exception {
      HostGate.SHARED.await(url);
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .header("User-Agent", "MultiTiers-Placement")
         .header("Accept", "application/json")
         .timeout(Duration.ofSeconds(15L))
         .GET()
         .build();
      HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
      HostGate.SHARED.report(url, response);
      if (response.statusCode() != 200) {
         throw new IllegalStateException("HTTP " + response.statusCode());
      }

      return JsonParser.parseString(response.body()).getAsJsonObject();
   }
}
