package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.multitiers.gui.TiersView;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** PVPHQ's progress towards the next tier (TR), kept fresh while you hover a PVPHQ kit. */
public final class PvphqTr {
   private static final long REFRESH_MS = 300000L;
   private static final Map<String, PvphqTr.Info> INFO = new ConcurrentHashMap<>();
   private static final Map<String, UUID> UUIDS = new ConcurrentHashMap<>();
   /** When each player may next be asked about, by lowercase name. */
   private static final Map<String, Long> NEXT = new ConcurrentHashMap<>();
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(task -> {
      Thread t = new Thread(task, "MultiTiers-PvPHQ-TR");
      t.setDaemon(true);
      return t;
   });
   private static volatile String lastName = "";

   private record Info(
      int rating, String tier, String next, int progress, int target, boolean hasTr, boolean recalibrating, int recalGames, int recalTarget,
      String testType, String testTier, int testGames, int testTarget, long at
   ) {
   }

   /** How far along a kit is towards its next tier. {@code series} is the promotion or defense under way, or null. */
   public record Progress(String next, float fraction, String series) {
   }

   /** Null when PVPHQ gives nothing to measure: recalibrating, the top tier, or not fetched. */
   public static PvphqTr.Progress progress(String name, String kit) {
      PvphqTr.Info info = INFO.get(name.toLowerCase(Locale.ROOT) + "|" + kit);
      if (info == null || info.recalibrating() || !info.hasTr() || info.target() <= 0 || info.next().isEmpty()) {
         return null;
      }

      float fraction = Math.max(0.0F, Math.min(1.0F, (float)info.progress() / info.target()));
      return new PvphqTr.Progress(info.next(), fraction, series(info));
   }

   private static String series(PvphqTr.Info info) {
      if (info.testTarget() <= 0 || info.testTier().isEmpty()) {
         return null;
      }

      String what = info.testType().equals("DEFENSE") ? "Defending " : "Promotion to ";
      return what + info.testTier() + ": game " + info.testGames() + " of " + info.testTarget();
   }

   private PvphqTr() {
   }

   /** Called with every PVPHQ profile that's fetched. */
   static void record(UUID uuid, JsonObject profile) {
      try {
         String name = text(profile, "name").toLowerCase(Locale.ROOT);
         if (name.isEmpty()) {
            return;
         }

         long now = System.currentTimeMillis();
         UUIDS.put(name, uuid);
         lastName = name;
         NEXT.put(name, now + REFRESH_MS);
         if (profile.get("ranked") instanceof JsonArray ranked) {
            for (JsonElement element : ranked) {
               if (element instanceof JsonObject kit) {
                  INFO.put(
                     name + "|" + PointsX.mode(text(kit, "gametype").toLowerCase(Locale.ROOT)),
                     new PvphqTr.Info(
                        number(kit, "rating"), text(kit, "tier"), text(kit, "nextTier"), number(kit, "tierProgress"), number(kit, "trTarget"),
                        flag(kit, "hasTr"), flag(kit, "recalibrating"), number(kit, "recalGames"), number(kit, "recalTarget"),
                        text(kit, "testType"), text(kit, "testTier"), number(kit, "testGames"), number(kit, "testTarget"), now
                     )
                  );
               }
            }
         }
      } catch (RuntimeException e) {
         // an unexpected answer just means no TR line
      }
   }

   public static void reset() {
      INFO.clear();
      NEXT.clear();
   }

   static UUID uuid(String name) {
      return UUIDS.get(name.toLowerCase(Locale.ROOT));
   }

   static int rating(String name, String kit) {
      PvphqTr.Info info = INFO.get(name.toLowerCase(Locale.ROOT) + "|" + kit);
      return info == null ? 0 : info.rating();
   }

   static String tier(String name, String kit) {
      PvphqTr.Info info = INFO.get(name.toLowerCase(Locale.ROOT) + "|" + kit);
      return info == null ? "" : info.tier();
   }

   static String lastName() {
      return lastName;
   }

   /** The extra tooltip lines for a ranking: placement, and for PVPHQ the progress to the next tier. */
   public static void addLines(List<TiersView.Line> lines, String player, TierList list, TierList.Mode mode) {
      Placement.add(lines, player, list, mode);
      if (list != TierList.PVPHQ) {
         return;
      }

      String name = (player != null && !player.isEmpty() ? player : lastName).toLowerCase(Locale.ROOT);
      refresh(name);
      PvphqTr.Info info = INFO.get(name + "|" + mode.id());
      if (info == null) {
         return;
      }

      int muted = -7563866;
      if (info.recalibrating()) {
         lines.add(new TiersView.Line("Recalibrating " + info.recalGames() + "/" + info.recalTarget(), muted, false));
      } else if (info.hasTr() && info.target() > 0) {
         int percent = Math.round(info.progress() * 100.0F / info.target());
         String next = info.next().isEmpty() ? "" : "  •  next " + info.next();
         lines.add(new TiersView.Line("TR " + info.progress() + "/" + info.target() + "  •  " + percent + "%" + next, -1, false));
      } else {
         return;
      }

      String series = series(info);
      if (series != null) {
         lines.add(new TiersView.Line(series, -10133, false));
      }

      long seconds = Math.max(0L, (System.currentTimeMillis() - info.at()) / 1000L);
      lines.add(new TiersView.Line("Live • updated " + seconds + "s ago", muted, false));
   }

   private static void refresh(String name) {
      UUID uuid = UUIDS.get(name);
      long now = System.currentTimeMillis();
      if (uuid == null || now < NEXT.getOrDefault(name, 0L)) {
         return;
      }

      NEXT.put(name, now + 30000L);
      QUEUE.execute(() -> {
         try {
            String url = "https://pvphq.com/api/v1/players/" + uuid;
            HostGate.SHARED.await(url);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
               .header("User-Agent", "MultiTiers-PvPHQ")
               .header("Accept", "application/json")
               .timeout(Duration.ofSeconds(15L))
               .GET()
               .build();
            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            HostGate.SHARED.report(url, response);
            if (response.statusCode() == 200) {
               record(uuid, JsonParser.parseString(response.body()).getAsJsonObject());
            }
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         } catch (Exception e) {
            // NEXT already holds off the retry
         }
      });
   }

   private static int number(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value != null && value.isJsonPrimitive() ? value.getAsInt() : 0;
   }

   private static boolean flag(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value != null && value.isJsonPrimitive() && value.getAsBoolean();
   }

   private static String text(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
   }
}
