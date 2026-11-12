package dev.multitiers.gui;

import java.util.function.Supplier;

public final class ThemeAction implements Supplier<String>, Runnable {
   public String get() {
      return Theme.isLight() ? "Light" : "Dark";
   }

   @Override
   public void run() {
      Theme.toggle();
      TiersScreen.reopen();
   }
}
