package dev.multitiers.tier;

import java.util.LinkedHashMap;
import java.util.Map;

public enum TierList {
   MCTIERS(
      "MCTiers",
      "https://mctiers.net/api/profile/",
      TierList.Format.PROFILE,
      -1525190,
      '\ue000',
      57600,
      "vanilla",
      "Vanilla",
      "uhc",
      "UHC",
      "pot",
      "Pot",
      "nethop",
      "Neth OP",
      "smp",
      "SMP",
      "sword",
      "Sword",
      "axe",
      "Axe",
      "mace",
      "Mace"
   ),
   PVPTIERS(
      "PvPTiers",
      "https://pvptiers.com/api/profile/",
      TierList.Format.PROFILE,
      -2076070,
      '\ue001',
      57856,
      "crystal",
      "Crystal",
      "sword",
      "Sword",
      "uhc",
      "UHC",
      "pot",
      "Pot",
      "neth_pot",
      "Neth Pot",
      "smp",
      "SMP",
      "axe",
      "Axe",
      "mace",
      "Mace"
   ),
   SUBTIERS(
      "SubTiers",
      "https://subtiers.net/api/profile/",
      TierList.Format.PROFILE,
      -10832641,
      '\ue002',
      58112,
      "minecart",
      "Minecart",
      "dia_crystal",
      "Dia Crystal",
      "debuff",
      "Debuff",
      "elytra",
      "Elytra",
      "speed",
      "Speed",
      "creeper",
      "Creeper",
      "manhunt",
      "Manhunt",
      "dia_smp",
      "Dia SMP",
      "bow",
      "Bow",
      "bed",
      "Bed",
      "og_vanilla",
      "OG Vanilla",
      "trident",
      "Trident"
   ),
   MCPVP(
      "MCPVP",
      "https://www.mcpvp.com/tiers/search",
      TierList.Format.MCPVP,
      -34148,
      '\ue005',
      58880,
      "sword",
      "Sword",
      "crystal",
      "Crystal",
      "uhc",
      "UHC",
      "pot",
      "Pot",
      "netherite-pot",
      "Neth Pot",
      "smp",
      "SMP",
      "diamond-smp",
      "Diamond SMP",
      "mace",
      "Mace",
      "spear",
      "Spear",
      "cart",
      "Cart",
      "shield",
      "Shield",
      "bow",
      "Bow",
      "creeper",
      "Creeper",
      "early-game",
      "Early Game",
      "late-game",
      "Late Game",
      "end-game",
      "End Game"
   ),
   PVPHQ(
      "PVPHQ",
      "https://pvphq.com/api/v1/players/",
      TierList.Format.PVPHQ,
      -7347288,
      '\ue003',
      58624,
      "sword",
      "Sword",
      "axe",
      "Axe",
      "uhc",
      "UHC",
      "vanilla",
      "Vanilla",
      "mace",
      "Mace",
      "spear_mace",
      "Spear Mace",
      "cart",
      "Minecart",
      "pot",
      "Pot",
      "netherite_pot",
      "Neth OP",
      "smp",
      "SMP",
      "diamond_smp",
      "Dia SMP"
   ),
   TIERTESTS(
      "TierTests",
      "https://api.tiertests.com/v1",
      TierList.Format.TIERTESTS,
      -4944641,
      '\ue004',
      59136,
      "sword",
      "Sword",
      "crystal",
      "Crystal",
      "uhc",
      "UHC",
      "neth",
      "Neth Pot",
      "smp",
      "SMP",
      "mace",
      "Mace"
   ),
   MACE_SUBMODES(
      "Mace Submodes",
      "https://msm.macepvp.site/api/v1/players/",
      TierList.Format.MACE_SUBMODES,
      -24765,
      '\ue410',
      58368,
      "rod-mace",
      "Rod Mace",
      "og-mace",
      "OG Mace",
      "lt-mace",
      "LT Mace",
      "rocket-mace",
      "Rocket Mace",
      "ht-mace",
      "HT Mace",
      "spear-mace",
      "Spear Mace"
   );

   public final String displayName;
   public final String apiBase;
   public final TierList.Format format;
   public final int accent;
   public final char logoGlyph;
   private final Map<String, TierList.Mode> modes = new LinkedHashMap<>();

   private TierList(String displayName, String apiBase, TierList.Format format, int accent, char logoGlyph, int firstGlyph, String... idTitlePairs) {
      this.displayName = displayName;
      this.apiBase = apiBase;
      this.format = format;
      this.accent = accent;
      this.logoGlyph = logoGlyph;

      for (int i = 0; i < idTitlePairs.length; i += 2) {
         String id = idTitlePairs[i];
         char glyph = firstGlyph == 0 ? 0 : (char)(firstGlyph + i / 2);
         this.modes.put(id, new TierList.Mode(id, idTitlePairs[i + 1], glyph));
      }
   }

   public boolean hasLogo() {
      return this.logoGlyph != 0;
   }

   public TierList.Mode mode(String id) {
      id = Labels.alias(id);
      TierList.Mode var2 = this.modes.get(id);
      return var2 != null ? var2 : new TierList.Mode(id, prettify(id), '\u0000');
   }

   public java.util.Set<String> modeIds() {
      return java.util.Collections.unmodifiableSet(this.modes.keySet());
   }

   public int order(String id) {
      int i = 0;

      for (String key : this.modes.keySet()) {
         if (key.equals(id)) {
            return i;
         }

         i++;
      }

      return Integer.MAX_VALUE;
   }

   private static String prettify(String id) {
      return Labels.prettify(id);
   }

   public static enum Format {
      MACE_SUBMODES,
      TIERTESTS,
      PROFILE,
      MCPVP,
      PVPHQ;
   }

   public record Mode(String id, String title, char glyph) {
      public Mode(String id, String title, char glyph) {
         this.id = id;
         this.title = Labels.title(title);
         this.glyph = glyph;
      }
   }
}
