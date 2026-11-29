package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;

/** Last week's answers, kept on disk for when a tier list can't be reached. */
final class DiskCache {
   static final long MAX_AGE_MS = 604800000L;
   private static final ExecutorService IO = Executors.newSingleThreadExecutor(task -> {
      Thread t = new Thread(task, "MultiTiers-Cache");
      t.setDaemon(true);
      return t;
   });

   private DiskCache() {
   }

   private static Path file(TierList list, UUID uuid) {
      return FabricLoader.getInstance().getConfigDir().resolve("multitiers-cache").resolve(list.name()).resolve(uuid + ".json");
   }

   static void save(TierList list, UUID uuid, TierProfile profile) {
      String json = toJson(profile, System.currentTimeMillis()).toString();
      IO.execute(() -> {
         try {
            Path file = file(list, uuid);
            Files.createDirectories(file.getParent());
            Files.writeString(file, json);
         } catch (IOException | RuntimeException e) {
            // only a cache: the next successful fetch writes it again
         }
      });
   }

   /** The saved profile, or null if there is none, it's too old or it can't be read. */
   static TierProfile load(TierList list, UUID uuid) {
      try {
         Path file = file(list, uuid);
         return Files.exists(file)
            ? fromJson(list, JsonParser.parseString(Files.readString(file)).getAsJsonObject(), System.currentTimeMillis())
            : null;
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   static JsonObject toJson(TierProfile profile, long now) {
      JsonObject root = new JsonObject();
      root.addProperty("savedAt", now);
      root.addProperty("name", profile.name());
      root.addProperty("region", profile.region());
      root.addProperty("points", profile.points());
      root.addProperty("overall", profile.overall());
      JsonArray rankings = new JsonArray();

      for (Ranking r : profile.rankings()) {
         JsonObject entry = new JsonObject();
         entry.addProperty("mode", r.mode());
         entry.addProperty("tier", r.tier());
         entry.addProperty("pos", r.pos());
         entry.addProperty("peakTier", r.peakTier());
         entry.addProperty("peakPos", r.peakPos());
         entry.addProperty("attained", r.attained());
         entry.addProperty("retired", r.retired());
         entry.addProperty("graded", r.graded());
         rankings.add(entry);
      }

      root.add("rankings", rankings);
      return root;
   }

   static TierProfile fromJson(TierList list, JsonObject root, long now) {
      if (now - root.get("savedAt").getAsLong() > MAX_AGE_MS) {
         return null;
      }

      List<Ranking> rankings = new ArrayList<>();

      for (JsonElement element : root.getAsJsonArray("rankings")) {
         JsonObject r = element.getAsJsonObject();
         rankings.add(new Ranking(
            r.get("mode").getAsString(),
            r.get("tier").getAsInt(),
            r.get("pos").getAsInt(),
            r.get("peakTier").getAsInt(),
            r.get("peakPos").getAsInt(),
            r.get("attained").getAsLong(),
            r.get("retired").getAsBoolean(),
            r.get("graded").getAsBoolean()
         ));
      }

      return TierProfile.of(
         list, root.get("name").getAsString(), root.get("region").getAsString(), root.get("points").getAsInt(), root.get("overall").getAsInt(), rankings
      );
   }
}
