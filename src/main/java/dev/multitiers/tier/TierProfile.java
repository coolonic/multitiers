package dev.multitiers.tier;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map.Entry;

public record TierProfile(TierList list, String name, String region, int points, int overall, List<Ranking> rankings) {
   public static TierProfile parse(TierList list, JsonObject obj) {
      List<Ranking> rankings = new ArrayList<>();
      JsonElement rankingsEl = obj.get("rankings");
      if (rankingsEl != null && rankingsEl.isJsonObject()) {
         for (Entry<String, JsonElement> e : rankingsEl.getAsJsonObject().entrySet()) {
            if (e.getValue().isJsonObject()) {
               JsonObject r = e.getValue().getAsJsonObject();
               if (r.has("tier") && !r.get("tier").isJsonNull() && r.has("pos") && !r.get("pos").isJsonNull()) {
                  rankings.add(Ranking.parse(e.getKey(), r));
               }
            }
         }
      }

      rankings.sort(Comparator.comparingInt(rx -> list.order(rx.mode())));
      return new TierProfile(
         list,
         str(obj, "name", "?"),
         str(obj, "region", "??"),
         obj.has("points") && !obj.get("points").isJsonNull() ? obj.get("points").getAsInt() : 0,
         obj.has("overall") && !obj.get("overall").isJsonNull() ? obj.get("overall").getAsInt() : 0,
         List.copyOf(rankings)
      );
   }

   public static TierProfile of(TierList list, String name, String region, int points, int overall, List<Ranking> rankings) {
      List<Ranking> sorted = new ArrayList<>(rankings);
      sorted.sort(Comparator.comparingInt(r -> list.order(r.mode())));
      return new TierProfile(list, name, region, points, overall, List.copyOf(sorted));
   }

   private static String str(JsonObject obj, String key, String fallback) {
      JsonElement el = obj.get(key);
      return el != null && !el.isJsonNull() ? el.getAsString() : fallback;
   }

   private List<Ranking> visible(boolean includeRetired) {
      return includeRetired ? this.rankings : this.rankings.stream().filter(r -> !r.retired()).toList();
   }

   public List<Ranking> select(DisplayMode mode, boolean includeRetired) {
      List<Ranking> pool = this.visible(includeRetired);
      if (pool.isEmpty()) {
         return List.of();
      } else {
         return switch (mode) {
            case ALL -> pool;
            case HIGHEST -> List.of(
               pool.stream()
                  .min(
                     Comparator.comparingInt(Ranking::score)
                        .thenComparing(Ranking::retired)
                        .thenComparing(Comparator.comparingLong(Ranking::attained).reversed())
                  )
                  .orElseThrow()
            );
            case RECENT -> List.of(
               pool.stream().max(Comparator.comparingLong(Ranking::attained).thenComparing(Comparator.comparingInt(Ranking::score).reversed())).orElseThrow()
            );
         };
      }
   }

   public List<Ranking> selectMode(List<String> modes, boolean includeRetired) {
      List<Ranking> pool = this.visible(includeRetired);

      for (String mode : modes) {
         for (Ranking r : pool) {
            if (r.mode().equals(mode)) {
               return List.of(r);
            }
         }
      }

      return List.of();
   }

   public String title() {
      int masterAt = this.list == TierList.PVPTIERS ? 200 : 250;
      if (this.list != TierList.PVPTIERS && this.points >= 400) {
         return "Combat Grandmaster";
      } else if (this.points >= masterAt) {
         return "Combat Master";
      } else if (this.points >= 100) {
         return "Combat Ace";
      } else if (this.points >= 50) {
         return "Combat Specialist";
      } else if (this.points >= 20) {
         return "Combat Cadet";
      } else {
         return this.points >= 10 ? "Combat Novice" : "Rookie";
      }
   }

   public int titleColor() {
      int masterAt = this.list == TierList.PVPTIERS ? 200 : 250;
      if (this.points >= masterAt) {
         return -139193;
      } else if (this.points >= 100) {
         return -154449;
      } else if (this.points >= 50) {
         return -2575106;
      } else {
         return this.points >= 10 ? -3885571 : -3025445;
      }
   }

   public int regionColor() {
      String var1 = this.region.toUpperCase();

      return switch (var1) {
         case "EU" -> -7736932;
         case "NA" -> -2532246;
         case "AS" -> -5275759;
         case "AU", "OC" -> -2773632;
         case "SA" -> -10629924;
         case "ME" -> -9640;
         case "AF" -> -5215294;
         default -> -5592406;
      };
   }
}
