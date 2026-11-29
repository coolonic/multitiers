package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
import dev.multitiers.MultiTiers;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

public final class TierCache {
   // Tiers change after a test, which is days apart. Opening the menu or searching someone asks again sooner.
   private static final long FOUND_TTL = Duration.ofMinutes(30L).toMillis();
   // most players on a server aren't ranked, so this is the answer worth remembering longest
   private static final long NOT_FOUND_TTL = Duration.ofMinutes(60L).toMillis();
   private static final long ERROR_TTL = Duration.ofSeconds(60L).toMillis();
   private static final long BOARD_TTL = Duration.ofMinutes(30L).toMillis();
   private static final long UNKNOWN_NAME_TTL = Duration.ofMinutes(5L).toMillis();
   private static final int THREADS_PER_LIST = 2;
   private static final long NAME_TTL = Duration.ofMinutes(30L).toMillis();
   private static final AtomicInteger THREAD_ID = new AtomicInteger();
   private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
   private static final Map<TierList, ExecutorService> QUEUES = new ConcurrentHashMap<>();
   private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5L)).followRedirects(Redirect.NORMAL).build();
   private static final Map<UUID, Map<TierList, TierCache.Entry>> PROFILES = new ConcurrentHashMap<>();
   private static final Map<String, TierCache.NameEntry> NAMES = new ConcurrentHashMap<>();
   private static final Map<TierList, TierCache.Board> BOARDS = new ConcurrentHashMap<>();

   private TierCache() {
   }

   public static TierCache.Entry get(UUID uuid, TierList list) {
      Map<TierList, TierCache.Entry> lists = PROFILES.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
      TierCache.Entry entry = lists.get(list);
      if (entry != null && !entry.expired()) {
         return entry;
      } else {
         TierCache.Entry loading = new TierCache.Entry(TierCache.State.LOADING, entry != null ? entry.profile() : null, 0L);
         if (entry == null ? lists.putIfAbsent(list, loading) == null : lists.replace(list, entry, loading)) {
            fetch(uuid, list);
         }

         return lists.get(list);
      }
   }

   public static TierCache.Entry getForPlayer(UUID uuid, String name, TierList list) {
      McNames.put(uuid, name);
      UUID real = resolve(uuid, name);
      return real == null ? null : get(real, list);
   }

   public static UUID resolve(UUID uuid, String name) {
      if (uuid != null && uuid.version() == 4) {
         return uuid;
      } else if (uuid != null && uuid.version() == 2) {
         // servers give their NPCs version 2 ids; there's nobody to look up
         return null;
      } else if (name != null && PLAYER_NAME.matcher(name).matches()) {
         String key = name.toLowerCase(Locale.ROOT);
         TierCache.NameEntry entry = NAMES.get(key);
         if (entry != null && (entry.loading() || System.currentTimeMillis() <= entry.expiresAt())) {
            return entry.uuid().orElse(null);
         } else {
            NAMES.put(key, new TierCache.NameEntry(Optional.empty(), true, 0L));
            NameResolver.resolve(name).whenComplete((profile, err) -> {
               Optional<UUID> resolved = err == null ? profile.map(GameProfile::id) : Optional.empty();
               long ttl = resolved.isPresent() ? NAME_TTL : UNKNOWN_NAME_TTL;
               NAMES.put(key, new TierCache.NameEntry(resolved, false, System.currentTimeMillis() + ttl));
            });
            return null;
         }
      } else {
         return null;
      }
   }

   public static CompletableFuture<Optional<GameProfile>> lookup(String name) {
      return Msm.fallback(NameResolver.resolveLatest(name).thenApply(profile -> {
         profile.ifPresent(p -> {
            NAMES.put(p.name().toLowerCase(Locale.ROOT), new TierCache.NameEntry(Optional.of(p.id()), false, System.currentTimeMillis() + NAME_TTL));
            refresh(p.id());
         });
         return profile;
      }), name);
   }

   public static void refresh(UUID uuid) {
      PROFILES.remove(uuid);

      for (TierList list : TierList.values()) {
         get(uuid, list);
      }
   }

   /** Asks again about this player the next time they're read, if the answers are older than {@code ageMs}. */
   public static void expireOlderThan(UUID uuid, long ageMs) {
      Map<TierList, TierCache.Entry> lists = PROFILES.get(uuid);
      if (lists != null) {
         long now = System.currentTimeMillis();
         lists.replaceAll((list, e) -> {
            long ttl = e.state() == TierCache.State.FOUND ? FOUND_TTL : NOT_FOUND_TTL;
            boolean answered = e.state() == TierCache.State.FOUND || e.state() == TierCache.State.NOT_FOUND;
            return answered && now - (e.expiresAt() - ttl) > ageMs ? new TierCache.Entry(e.state(), e.profile(), 0L) : e;
         });
      }
   }

   /**
    * PVPHQ doesn't say where a player is placed; finding out means searching its leaderboard. Only worth doing for a
    * profile somebody is actually looking at.
    */
   public static void requestPlacement(UUID uuid) {
      Map<TierList, TierCache.Entry> lists = PROFILES.get(uuid);
      TierCache.Entry entry = lists == null ? null : lists.get(TierList.PVPHQ);
      if (entry != null && entry.profile() != null && entry.profile().overall() == 0) {
         PvphqRank.request(uuid, entry.profile().points());
      }
   }

   static void setOverall(UUID uuid, TierList list, int overall) {
      Map<TierList, TierCache.Entry> lists = PROFILES.get(uuid);
      if (lists != null) {
         lists.computeIfPresent(list, (l, e) -> {
            TierProfile p = e.profile();
            return p == null || p.overall() == overall
               ? e
               : new TierCache.Entry(e.state(), new TierProfile(p.list(), p.name(), p.region(), p.points(), overall, p.rankings()), e.expiresAt());
         });
      }
   }

   public static void clear() {
      PROFILES.clear();
      NAMES.clear();
   }

   /**
    * Each list has its own queue so that one slow site can't hold up the rest. The newest request runs first: it's
    * the player you're looking at now.
    */
   private static ExecutorService queue(TierList list) {
      return QUEUES.computeIfAbsent(list, l -> {
         LinkedBlockingDeque<Runnable> newestFirst = new LinkedBlockingDeque<>() {
            @Override
            public boolean offer(Runnable task) {
               return this.offerFirst(task);
            }
         };
         return new ThreadPoolExecutor(THREADS_PER_LIST, THREADS_PER_LIST, 0L, TimeUnit.MILLISECONDS, newestFirst, task -> {
            Thread t = new Thread(task, "MultiTiers-" + l.name() + "-" + THREAD_ID.incrementAndGet());
            t.setDaemon(true);
            return t;
         });
      });
   }

   private static void fetch(UUID uuid, TierList list) {
      queue(list).execute(() -> {
         TierCache.Entry result;
         try {
            result = switch (list.format) {
               case PROFILE -> fetchProfile(uuid, list);
               case MCPVP -> fetchMcpvp(uuid, list);
               case PVPHQ -> fetchPvphq(uuid, list);
               case TIERTESTS -> fetchTiertests(uuid, list);
               case MACE_SUBMODES -> fetchMaceSubmodes(uuid, list);
            };
         } catch (Exception e) {
            MultiTiers.LOGGER.debug("Failed to fetch {} profile for {}", new Object[]{list.displayName, uuid, e});
            result = new TierCache.Entry(TierCache.State.ERROR, null, System.currentTimeMillis() + ERROR_TTL);
         }

         if (result.state() == TierCache.State.FOUND) {
            DiskCache.save(list, uuid, result.profile());
         } else if (result.state() == TierCache.State.ERROR) {
            // the site is down or busy: last week's answer beats none
            TierProfile saved = DiskCache.load(list, uuid);
            if (saved != null) {
               result = new TierCache.Entry(TierCache.State.FOUND, saved, System.currentTimeMillis() + ERROR_TTL);
            }
         }
         Map<TierList, TierCache.Entry> lists = PROFILES.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
         TierCache.Entry previous = lists.get(list);
         if (result.state() == TierCache.State.ERROR && previous != null && previous.profile() != null) {
            result = new TierCache.Entry(TierCache.State.FOUND, previous.profile(), result.expiresAt());
         }

         lists.put(list, result);
      });
   }

   private static HttpResponse<String> send(String url) throws Exception {
      HttpResponse var10000 = McNames.intercept(url);
      if (var10000 != null) {
         return var10000;
      } else {
         HostGate.SHARED.await(url);
         HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "MultiTiers/" + MultiTiers.VERSION)
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(10L))
            .GET()
            .build();
         var10000 = CLIENT.send(request, BodyHandlers.ofString());
         HostGate.SHARED.report(url, var10000);
         return var10000;
      }
   }

   private static TierCache.Entry found(TierProfile profile) {
      return new TierCache.Entry(TierCache.State.FOUND, profile, System.currentTimeMillis() + FOUND_TTL);
   }

   private static TierCache.Entry notFound() {
      return new TierCache.Entry(TierCache.State.NOT_FOUND, null, System.currentTimeMillis() + NOT_FOUND_TTL);
   }

   private static TierCache.Entry failed(TierList list, UUID uuid, int status) {
      MultiTiers.LOGGER.debug("{} returned HTTP {} for {}", new Object[]{list.displayName, status, uuid});
      return new TierCache.Entry(TierCache.State.ERROR, null, System.currentTimeMillis() + ERROR_TTL);
   }

   private static TierCache.Entry fetchProfile(UUID uuid, TierList list) throws Exception {
      HttpResponse<String> response = send(list.apiBase + uuid.toString().replace("-", ""));
      if (response.statusCode() == 404) {
         return notFound();
      } else if (response.statusCode() != 200) {
         return failed(list, uuid, response.statusCode());
      } else {
         JsonElement json = JsonParser.parseString(response.body());
         return json.isJsonObject() && json.getAsJsonObject().has("name") ? found(TierProfile.parse(list, json.getAsJsonObject())) : notFound();
      }
   }

   private static TierCache.Entry fetchMaceSubmodes(UUID uuid, TierList list) throws Exception {
      HttpResponse<String> response = send(list.apiBase + Msm.key(uuid));
      if (response.statusCode() == 404) {
         return notFound();
      } else if (response.statusCode() != 200) {
         return failed(list, uuid, response.statusCode());
      } else {
         JsonElement json = JsonParser.parseString(response.body());
         if (json.isJsonObject() && json.getAsJsonObject().get("data") instanceof JsonObject data) {
            ArrayList var14 = new ArrayList();
            JsonElement var7 = data.get("rankings");
            if (var7 instanceof JsonArray) {
               for (JsonElement el : (JsonArray)var7) {
                  if (el.isJsonObject()) {
                     JsonObject entry = el.getAsJsonObject();
                     if (isString(entry.get("kitId")) && isString(entry.get("tierName"))) {
                        String mode = entry.get("kitId").getAsString();
                        Ranking ranking = Ranking.parseLabel(
                           mode, entry.get("tierName").getAsString().trim().toUpperCase(Locale.ROOT), isTrue(entry.get("retired"))
                        );
                        if (ranking != null) {
                           String peakLabel = isString(entry.get("peakTierId")) ? entry.get("peakTierId").getAsString().trim().toUpperCase(Locale.ROOT) : "";
                           Ranking peak = Ranking.parseLabel(mode, peakLabel.startsWith("R") ? peakLabel.substring(1) : peakLabel, false);
                           var14.add(peak == null ? ranking : new Ranking(mode, ranking.tier(), ranking.pos(), peak.tier(), peak.pos(), 0L, ranking.retired()));
                        }
                     }
                  }
               }
            }

            return found(
               withStanding(
                  uuid,
                  list,
                  TierProfile.of(
                     list,
                     isString(data.get("username")) ? data.get("username").getAsString() : uuid.toString(),
                     isString(data.get("region")) ? data.get("region").getAsString().toUpperCase(Locale.ROOT) : "??",
                     PointsX.total(var14, list),
                     0,
                     var14
                  )
               )
            );
         } else {
            return notFound();
         }
      }
   }

   private static TierCache.Entry fetchTiertests(UUID uuid, TierList list) throws Exception {
      HttpResponse<String> response = send(list.apiBase + "/tiers/current/all?minecraftUuid=" + uuid);
      if (response.statusCode() == 404) {
         return notFound();
      } else if (response.statusCode() != 200) {
         return failed(list, uuid, response.statusCode());
      } else {
         JsonElement json = JsonParser.parseString(response.body());
         if (json.isJsonObject() && json.getAsJsonObject().get("data") instanceof JsonArray data && !data.isEmpty()) {
            List<Ranking> rankings = new ArrayList<>();
            String name = uuid.toString();
            String region = "??";
            int points = 0;
            int overall = 0;

            for (JsonElement el : data) {
               if (el.isJsonObject()) {
                  JsonObject entry = el.getAsJsonObject();
                  if (entry.get("user") instanceof JsonObject user) {
                     if (isString(user.get("username"))) {
                        name = user.get("username").getAsString();
                     }

                     if (isString(user.get("region"))) {
                        region = user.get("region").getAsString();
                     }
                  }

                  if (entry.get("rankModern") instanceof JsonObject rank) {
                     if (rank.get("points") instanceof JsonPrimitive p && p.isNumber()) {
                        points = p.getAsInt();
                     }

                     if (rank.get("rank") instanceof JsonPrimitive r && r.isNumber()) {
                        overall = r.getAsInt();
                     }
                  }

                  if (entry.get("gamemode") instanceof JsonObject mode
                     && isString(mode.get("name"))
                     && isString(entry.get("tier"))
                     && (!isString(mode.get("version")) || mode.get("version").getAsString().equalsIgnoreCase("MODERN"))) {
                     Ranking ranking = Ranking.parseGrade(
                        mode.get("name").getAsString().toLowerCase(Locale.ROOT), entry.get("tier").getAsString(), isTrue(entry.get("retired"))
                     );
                     if (ranking != null) {
                        rankings.add(ranking);
                     }
                  }
               }
            }

            points = 0;

            for (Ranking r : rankings) {
               points += r.points(list);
            }

            points = PointsX.total(rankings, list);
            return found(TierProfile.of(list, name, region, points, overall, rankings));
         } else {
            return notFound();
         }
      }
   }

   private static TierCache.Entry fetchPvphq(UUID uuid, TierList list) throws Exception {
      HttpResponse<String> response = send(list.apiBase + uuid);
      if (response.statusCode() == 404) {
         return notFound();
      } else if (response.statusCode() != 200) {
         return failed(list, uuid, response.statusCode());
      } else {
         JsonElement json = JsonParser.parseString(response.body());
         if (!json.isJsonObject()) {
            return notFound();
         } else {
            JsonObject root = json.getAsJsonObject();
            PvphqTr.record(uuid, root);
            List<Ranking> rankings = new ArrayList<>();
            JsonElement var7 = root.get("ranked");
            if (var7 instanceof JsonArray) {
               for (JsonElement el : (JsonArray)var7) {
                  if (el.isJsonObject()) {
                     JsonObject entry = el.getAsJsonObject();
                     if (!isTrue(entry.get("unranked")) && isString(entry.get("gametype")) && isString(entry.get("tier"))) {
                        Ranking ranking = Ranking.parseLabel(
                           PointsX.mode(entry.get("gametype").getAsString().toLowerCase(Locale.ROOT)),
                           entry.get("tier").getAsString().trim().toUpperCase(Locale.ROOT),
                           false
                        );
                        if (ranking != null) {
                           rankings.add(ranking);
                        }
                     }
                  }
               }
            }

            String name = isString(root.get("name")) ? root.get("name").getAsString() : uuid.toString();
            return found(TierProfile.of(list, name, PointsX.region(root), PvphqRank.points(root, rankings, list), PvphqRank.known(uuid), rankings));
         }
      }
   }

   private static TierCache.Entry fetchMcpvp(UUID uuid, TierList list) throws Exception {
      String undashed = uuid.toString().replace("-", "");
      HttpResponse<String> nameResponse = send("https://sessionserver.mojang.com/session/minecraft/profile/" + undashed);
      if (nameResponse.statusCode() == 204 || nameResponse.statusCode() == 404) {
         return notFound();
      } else if (nameResponse.statusCode() != 200) {
         return failed(list, uuid, nameResponse.statusCode());
      } else {
         JsonElement nameJson = JsonParser.parseString(nameResponse.body());
         if (nameJson.isJsonObject() && isString(nameJson.getAsJsonObject().get("name"))) {
            String name = nameJson.getAsJsonObject().get("name").getAsString();
            HttpResponse<String> response = send(list.apiBase + "?q=" + name + "&kit=overall&include_retired=0");
            if (response.statusCode() == 404 || response.statusCode() == 422) {
               return notFound();
            } else if (response.statusCode() != 200) {
               return failed(list, uuid, response.statusCode());
            } else {
               JsonElement json = JsonParser.parseString(response.body());
               if (json.isJsonObject()) {
                  JsonElement var9 = json.getAsJsonObject().get("players");
                  if (var9 instanceof JsonArray) {
                     for (JsonElement el : (JsonArray)var9) {
                        if (el.isJsonObject()) {
                           JsonObject player = el.getAsJsonObject();
                           if (isString(player.get("uuid")) && player.get("uuid").getAsString().replace("-", "").equalsIgnoreCase(undashed)) {
                              JsonObject retired = player.get("kitRetired") instanceof JsonObject o ? o : new JsonObject();
                              List<Ranking> rankings = new ArrayList<>();
                              if (player.get("kitRanks") instanceof JsonObject kitRanks) {
                                 for (Map.Entry<String, JsonElement> kit : kitRanks.entrySet()) {
                                    if (isString(kit.getValue())) {
                                       Ranking ranking = Ranking.parseLabel(
                                          kit.getKey(), kit.getValue().getAsString().trim().toUpperCase(Locale.ROOT), isTrue(retired.get(kit.getKey()))
                                       );
                                       if (ranking != null) {
                                          rankings.add(ranking);
                                       }
                                    }
                                 }
                              }

                              return found(
                                 TierProfile.of(
                                    list,
                                    isString(player.get("name")) ? player.get("name").getAsString() : name,
                                    isString(player.get("region")) ? player.get("region").getAsString() : "??",
                                    player.get("points") instanceof JsonPrimitive p && p.isNumber() ? p.getAsInt() : 0,
                                    player.get("rank") instanceof JsonPrimitive r && r.isNumber() ? r.getAsInt() : 0,
                                    rankings
                                 )
                              );
                           }
                        }
                     }

                     return notFound();
                  }
               }

               return notFound();
            }
         } else {
            return notFound();
         }
      }
   }

   private static String key(UUID uuid) {
      return Msm.standingKey(uuid);
   }

   private static TierProfile withStanding(UUID uuid, TierList list, TierProfile profile) {
      TierCache.Board board = BOARDS.computeIfAbsent(list, k -> new TierCache.Board());
      if (System.currentTimeMillis() > board.expiresAt && !board.loading) {
         board.loading = true;
         Thread t = new Thread(() -> loadBoard(list, board), "MultiTiers-Board-" + list.name());
         t.setDaemon(true);
         t.start();
      }

      TierCache.Standing s = board.standings.get(key(uuid));
      return s == null ? profile : new TierProfile(profile.list(), profile.name(), profile.region(), s.points(), s.rank(), profile.rankings());
   }

   private static void loadBoard(TierList list, TierCache.Board board) {
      try {
         Map<String, TierCache.Standing> map = new HashMap<>();
         MaceBoard.load(map);

         board.standings = map;
         board.expiresAt = System.currentTimeMillis() + BOARD_TTL;
         applyStandings(list, map);
      } catch (Exception var6) {
         MultiTiers.LOGGER.debug("Failed to load {} leaderboard", list.displayName, var6);
         board.expiresAt = System.currentTimeMillis() + ERROR_TTL;
      } finally {
         board.loading = false;
      }
   }

   private static void applyStandings(TierList list, Map<String, TierCache.Standing> map) {
      for (Map.Entry<UUID, Map<TierList, TierCache.Entry>> player : PROFILES.entrySet()) {
         TierCache.Entry entry = player.getValue().get(list);
         if (entry != null && entry.state() == TierCache.State.FOUND && entry.profile() != null) {
            TierCache.Standing s = map.get(key(player.getKey()));
            if (s != null) {
               TierProfile p = entry.profile();
               player.getValue()
                  .put(
                     list,
                     new TierCache.Entry(
                        TierCache.State.FOUND, new TierProfile(p.list(), p.name(), p.region(), s.points(), s.rank(), p.rankings()), entry.expiresAt()
                     )
                  );
            }
         }
      }
   }

   private static boolean isString(JsonElement el) {
      return el instanceof JsonPrimitive p && p.isString();
   }

   private static boolean isTrue(JsonElement el) {
      return el instanceof JsonPrimitive p && p.isBoolean() && p.getAsBoolean();
   }

   public static Map<TierList, TierCache.Entry> all(UUID uuid) {
      Map<TierList, TierCache.Entry> out = new EnumMap<>(TierList.class);

      for (TierList list : TierList.values()) {
         out.put(list, get(uuid, list));
      }

      return out;
   }

   private static final class Board {
      volatile Map<String, TierCache.Standing> standings = Map.of();
      volatile long expiresAt;
      volatile boolean loading;
   }

   public record Entry(TierCache.State state, TierProfile profile, long expiresAt) {
      boolean expired() {
         return this.state != TierCache.State.LOADING && System.currentTimeMillis() > this.expiresAt;
      }
   }

   private record NameEntry(Optional<UUID> uuid, boolean loading, long expiresAt) {
   }

    record Standing(int rank, int points) {
   }

   public static enum State {
      LOADING,
      FOUND,
      NOT_FOUND,
      ERROR;
   }
}
