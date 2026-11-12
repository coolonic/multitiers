package dev.multitiers.tier;

public enum DisplayMode {
   ALL("Every tier"),
   HIGHEST("Highest tier"),
   RECENT("Most recent tier");

   public final String title;

   private DisplayMode(String title) {
      this.title = title;
   }

   public DisplayMode next() {
      return values()[(this.ordinal() + 1) % values().length];
   }
}
