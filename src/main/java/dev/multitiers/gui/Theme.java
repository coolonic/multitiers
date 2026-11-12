package dev.multitiers.gui;

import dev.multitiers.tier.PointsX;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class Theme {
   private static volatile boolean light;
   private static boolean loaded;

   private Theme() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("multitiers-theme.txt");
   }

   private static synchronized void load() {
      if (!loaded) {
         loaded = true;

         try {
            Path var0 = file();
            if (Files.exists(var0)) {
               light = Files.readString(var0).trim().equalsIgnoreCase("light");
            }
         } catch (Throwable var1) {
            light = false;
         }
      }
   }

   public static boolean isLight() {
      load();
      return light;
   }

   public static synchronized void toggle() {
      load();
      light = !light;

      try {
         Files.writeString(file(), light ? "light" : "dark");
      } catch (Throwable var1) {
      }
   }

   public static int map(int var0) {
      load();
      return light ? PointsX.lm(var0) : var0;
   }

   public static int shadow(int var0) {
      return isLight() ? var0 & 16777215 : var0;
   }

   public static float shadowAlpha(float var0) {
      return isLight() ? 0.0F : var0;
   }

   private static int clamp(int var0) {
      return Math.max(0, Math.min(255, var0));
   }

   public static int hsl(int var0) {
      load();
      if (!light) {
         return var0;
      } else {
         int var1 = var0 & 0xFF000000;
         float var2 = (var0 >> 16 & 0xFF) / 255.0F;
         float var3 = (var0 >> 8 & 0xFF) / 255.0F;
         float var4 = (var0 & 0xFF) / 255.0F;
         float var5 = Math.max(var2, Math.max(var3, var4));
         float var6 = Math.min(var2, Math.min(var3, var4));
         float var7 = (var5 + var6) / 2.0F;
         float var8 = var5 - var6;
         float var9 = 0.0F;
         float var10 = 0.0F;
         if (var8 > 1.0E-6F) {
            var10 = var8 / (1.0F - Math.abs(2.0F * var7 - 1.0F));
            if (var5 == var2) {
               var9 = (var3 - var4) / var8 % 6.0F;
            } else if (var5 == var3) {
               var9 = (var4 - var2) / var8 + 2.0F;
            } else {
               var9 = (var2 - var3) / var8 + 4.0F;
            }

            var9 = (var9 * 60.0F + 360.0F) % 360.0F;
         }

         float var11 = 1.0F - var7;
         float var12 = (1.0F - Math.abs(2.0F * var11 - 1.0F)) * var10;
         float var13 = var12 * (1.0F - Math.abs(var9 / 60.0F % 2.0F - 1.0F));
         float var14 = var11 - var12 / 2.0F;
         int var18 = (int)(var9 / 60.0F);
         float var15;
         float var16;
         float var17;
         switch (var18) {
            case 0:
               var15 = var12;
               var16 = var13;
               var17 = 0.0F;
               break;
            case 1:
               var15 = var13;
               var16 = var12;
               var17 = 0.0F;
               break;
            case 2:
               var15 = 0.0F;
               var16 = var12;
               var17 = var13;
               break;
            case 3:
               var15 = 0.0F;
               var16 = var13;
               var17 = var12;
               break;
            case 4:
               var15 = var13;
               var16 = 0.0F;
               var17 = var12;
               break;
            default:
               var15 = var12;
               var16 = 0.0F;
               var17 = var13;
         }

         int var19 = Math.round((var15 + var14) * 255.0F);
         int var20 = Math.round((var16 + var14) * 255.0F);
         int var21 = Math.round((var17 + var14) * 255.0F);
         return var1 | clamp(var19) << 16 | clamp(var20) << 8 | clamp(var21);
      }
   }
}
