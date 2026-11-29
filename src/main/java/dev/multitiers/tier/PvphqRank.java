package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Where a player is placed on PVPHQ's overall leaderboard, found by searching it for their points. */
public final class PvphqRank {
   private static final String PAGE_URL = "https://pvphq.com/api/v1/leaderboard/ranked/overall?page=%d&size=100";
   private static final long TTL_MS = 1800000L;
   /** Players tied on points can spill over many pages; give up rather than read them all. */
   private static final int MAX_TIED_PAGES = 40;
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final Map<UUID, PvphqRank.Cached> RANKS = new ConcurrentHashMap<>();
   private static final Set<UUID> PENDING = ConcurrentHashMap.newKeySet();
   private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(task -> {
      Thread t = new Thread(task, "MultiTiers-PvPHQ-Rank");
      t.setDaemon(true);
      return t;
   });

   private record Cached(int rank, long at) {
   }

   private PvphqRank() {
   }

   /** The total PVPHQ reports, or the sum of the rankings if it reports none. */
   public static int points(JsonObject profile, List<Ranking> rankings, TierList list) {
      JsonElement overall = profile.get("overall");
      if (overall != null && overall.isJsonObject()) {
         JsonElement points = overall.getAsJsonObject().get("points");
         if (points != null && points.isJsonPrimitive()) {
            return points.getAsInt();
         }
      }

      return PointsX.total(rankings, list);
   }

   /** The placement found earlier, or 0. */
   static int known(UUID uuid) {
      PvphqRank.Cached cached = RANKS.get(uuid);
      return cached == null ? 0 : cached.rank();
   }

   /** Looks the placement up in the background, at most once per half hour, and writes it into the cached profile. */
   static void request(UUID uuid, int points) {
      PvphqRank.Cached cached = RANKS.get(uuid);
      if (cached != null && System.currentTimeMillis() - cached.at() < TTL_MS) {
         if (cached.rank() > 0) {
            TierCache.setOverall(uuid, TierList.PVPHQ, cached.rank());
         }
      } else if (PENDING.add(uuid)) {
         QUEUE.execute(() -> {
            try {
               int rank = search(uuid, points);
               RANKS.put(uuid, new PvphqRank.Cached(rank, System.currentTimeMillis()));
               if (rank > 0) {
                  TierCache.setOverall(uuid, TierList.PVPHQ, rank);
               }
            } catch (InterruptedException e) {
               Thread.currentThread().interrupt();
            } catch (Exception e) {
               // busy or unreachable: remember that for a minute so the open menu doesn't keep asking
               RANKS.put(uuid, new PvphqRank.Cached(0, System.currentTimeMillis() - TTL_MS + 60000L));
            } finally {
               PENDING.remove(uuid);
            }
         });
      }
   }

   public static void reset() {
      RANKS.clear();
   }

   private static int search(UUID uuid, int points) throws Exception {
      Map<Integer, JsonObject> pages = new HashMap<>();
      int total = page(pages, 0).getAsJsonObject("page").get("totalPages").getAsInt();
      // the board is sorted by points, so binary search for the first page that reaches down to ours
      int low = 0;
      int high = Math.max(0, total - 1);

      while (low < high) {
         int mid = low + high >>> 1;
         if (lowestPoints(page(pages, mid)) <= points) {
            high = mid;
         } else {
            low = mid + 1;
         }
      }

      String wanted = uuid.toString();

      for (int i = low; i < total && i < low + MAX_TIED_PAGES; i++) {
         for (JsonElement element : entries(page(pages, i))) {
            JsonObject entry = element.getAsJsonObject();
            if (wanted.equalsIgnoreCase(entry.get("uuid").getAsString())) {
               return entry.get("rank").getAsInt();
            }

            if (entry.get("points").getAsInt() < points) {
               return 0;
            }
         }
      }

      return 0;
   }

   private static JsonObject page(Map<Integer, JsonObject> pages, int index) throws Exception {
      JsonObject page = pages.get(index);
      if (page == null) {
         String url = String.format(PAGE_URL, index);
         HostGate.SHARED.await(url);
         HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "MultiTiers-PvPHQ")
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(15L))
            .GET()
            .build();
         HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
         HostGate.SHARED.report(url, response);
         if (response.statusCode() != 200) {
            throw new IllegalStateException("HTTP " + response.statusCode());
         }

         page = JsonParser.parseString(response.body()).getAsJsonObject();
         pages.put(index, page);
      }

      return page;
   }

   private static JsonArray entries(JsonObject page) {
      return page.getAsJsonArray("entries");
   }

   private static int lowestPoints(JsonObject page) {
      JsonArray entries = entries(page);
      return entries.isEmpty() ? Integer.MIN_VALUE : entries.get(entries.size() - 1).getAsJsonObject().get("points").getAsInt();
   }
}
