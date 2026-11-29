package dev.multitiers.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.multitiers.MultiTiers;
import dev.multitiers.tier.DisplayMode;
import dev.multitiers.tier.PointsX;
import dev.multitiers.tier.TierList;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("multitiers.json");
   private static Config instance = new Config();
   public boolean enabled = true;
   public boolean mctiers = true;
   public boolean pvptiers = true;
   public boolean subtiers = true;
   public boolean mcpvp = true;
   public boolean pvphq = true;
   public boolean tiertests = true;
   public boolean maceSubmodes = true;
   public DisplayMode displayMode = DisplayMode.HIGHEST;
   public boolean nametags = true;
   public boolean tabList = true;
   public boolean showIcons = true;
   public boolean showListLogos = false;
   public boolean showRetired = true;
   public boolean prefix = false;
   public boolean autoDetect = true;
   public boolean duelCard = true;
   public boolean separator = true;
   public boolean nametagOverride;
   public boolean detectMigrated;
   public boolean detectV2;

   public static Config get() {
      return instance;
   }

   public boolean isEnabled(TierList list) {
      return switch (list) {
         case MCTIERS -> this.mctiers;
         case PVPTIERS -> this.pvptiers;
         case SUBTIERS -> this.subtiers;
         case MCPVP -> this.mcpvp;
         case PVPHQ -> this.pvphq;
         case TIERTESTS -> this.tiertests;
         case MACE_SUBMODES -> this.maceSubmodes;
      };
   }

   public void setEnabled(TierList list, boolean value) {
      switch (list) {
         case MCTIERS:
            this.mctiers = value;
            break;
         case PVPTIERS:
            this.pvptiers = value;
            break;
         case SUBTIERS:
            this.subtiers = value;
            break;
         case MCPVP:
            this.mcpvp = value;
            break;
         case PVPHQ:
            this.pvphq = value;
            break;
         case TIERTESTS:
            this.tiertests = value;
            break;
         case MACE_SUBMODES:
            this.maceSubmodes = value;
      }
   }

   public static void load() {
      if (!Files.exists(PATH)) {
         save();
         PointsX.migrate();
      } else {
         try (Reader reader = Files.newBufferedReader(PATH)) {
            Config loaded = (Config)GSON.fromJson(reader, Config.class);
            if (loaded != null) {
               if (loaded.displayMode == null) {
                  loaded.displayMode = DisplayMode.HIGHEST;
               }

               instance = loaded;
            }
         } catch (Exception var5) {
            MultiTiers.LOGGER.warn("Could not read {}, using defaults", PATH, var5);
         }

         PointsX.migrate();
      }
   }

   public static void save() {
      try {
         Files.createDirectories(PATH.getParent());

         try (Writer writer = Files.newBufferedWriter(PATH)) {
            GSON.toJson(instance, writer);
         }
      } catch (Exception var5) {
         MultiTiers.LOGGER.warn("Could not save {}", PATH, var5);
      }
   }
}
