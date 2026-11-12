package dev.multitiers.tier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class DiskCache {
   private static final long MAX_AGE_MS = 604800000L;
   private static final ExecutorService IO = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "MultiTiers-Cache");
      var1.setDaemon(true);
      return var1;
   });

   private DiskCache() {
   }

   private static Path dir() {
      Path var0;
      try {
         Class var1 = Class.forName("net.fabricmc.loader.api.FabricLoader");
         Object var2 = var1.getMethod("getInstance").invoke(null);
         var0 = (Path)var1.getMethod("getConfigDir").invoke(var2);
      } catch (Throwable var3) {
         var0 = Path.of("config");
      }

      return var0.resolve("multitiers-cache");
   }

   private static Path file(TierList var0, UUID var1) {
      return dir().resolve(var0.name()).resolve(var1 + ".json");
   }

   static void save(TierList var0, UUID var1, TierProfile var2) {
      JsonObject var3 = new JsonObject();
      var3.addProperty("savedAt", System.currentTimeMillis());
      var3.addProperty("name", var2.name());
      var3.addProperty("region", var2.region());
      var3.addProperty("points", var2.points());
      var3.addProperty("overall", var2.overall());
      JsonArray var4 = new JsonArray();

      for (Ranking var6 : var2.rankings()) {
         JsonObject var7 = new JsonObject();
         var7.addProperty("mode", var6.mode());
         var7.addProperty("tier", var6.tier());
         var7.addProperty("pos", var6.pos());
         var7.addProperty("peakTier", var6.peakTier());
         var7.addProperty("peakPos", var6.peakPos());
         var7.addProperty("attained", var6.attained());
         var7.addProperty("retired", var6.retired());
         var7.addProperty("graded", var6.graded());
         var4.add(var7);
      }

      var3.add("rankings", var4);
      String var8 = var3.toString();
      IO.execute(() -> {
         try {
            Path var3x = file(var0, var1);
            Files.createDirectories(var3x.getParent());
            Files.writeString(var3x, var8);
         } catch (Throwable var4x) {
         }
      });
   }

   static TierProfile load(TierList var0, UUID var1) {
      try {
         Path var2 = file(var0, var1);
         if (!Files.exists(var2)) {
            return null;
         } else {
            JsonObject var3 = JsonParser.parseString(Files.readString(var2)).getAsJsonObject();
            if (System.currentTimeMillis() - var3.get("savedAt").getAsLong() > 604800000L) {
               return null;
            } else {
               ArrayList var4 = new ArrayList();

               for (JsonElement var6 : var3.getAsJsonArray("rankings")) {
                  JsonObject var7 = var6.getAsJsonObject();
                  var4.add(
                     new Ranking(
                        var7.get("mode").getAsString(),
                        var7.get("tier").getAsInt(),
                        var7.get("pos").getAsInt(),
                        var7.get("peakTier").getAsInt(),
                        var7.get("peakPos").getAsInt(),
                        var7.get("attained").getAsLong(),
                        var7.get("retired").getAsBoolean(),
                        var7.get("graded").getAsBoolean()
                     )
                  );
               }

               return TierProfile.of(
                  var0, var3.get("name").getAsString(), var3.get("region").getAsString(), var3.get("points").getAsInt(), var3.get("overall").getAsInt(), var4
               );
            }
         }
      } catch (Throwable var8) {
         return null;
      }
   }

   static Object apply(TierList var0, UUID var1, Object var2) {
      try {
         Class var3 = var2.getClass();
         Method var4 = var3.getDeclaredMethod("state");
         Method var5 = var3.getDeclaredMethod("profile");
         var4.setAccessible(true);
         var5.setAccessible(true);
         String var6 = String.valueOf(var4.invoke(var2));
         if (var6.equals("FOUND")) {
            if (var5.invoke(var2) instanceof TierProfile var13) {
               save(var0, var1, var13);
            }

            return var2;
         }

         if (var6.equals("ERROR")) {
            TierProfile var7 = load(var0, var1);
            if (var7 != null) {
               Class var8 = var4.getReturnType();
               Object var9 = var8.getMethod("valueOf", String.class).invoke(null, "FOUND");
               Constructor var10 = var3.getDeclaredConstructor(var8, TierProfile.class, long.class);
               var10.setAccessible(true);
               return var10.newInstance(var9, var7, System.currentTimeMillis() + 30000L);
            }
         }
      } catch (Throwable var11) {
      }

      return var2;
   }
}
