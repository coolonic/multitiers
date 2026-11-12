package dev.multitiers.gui;

public final class Crisp {
   private static volatile int gui = 1;

   private Crisp() {
   }

   public static int gui(int var0, int var1) {
      int var2 = Math.max(var0, var1);
      gui = var2;
      return var2;
   }

   public static float min(float var0, float var1) {
      float var2 = Math.min(var0, var1);
      return var2 < 1.0F ? var2 : (float)(Math.floor(var2 * 10.0F + 0.001F) / 10.0);
   }

   public static float center(float var0, float var1) {
      int var2 = Math.max(1, gui);
      float var3 = (var0 - var1) * var2 / 2.0F;
      return (float)Math.round(var3) / var2;
   }
}
