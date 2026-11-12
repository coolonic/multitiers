package dev.multitiers.render;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class Fonts {
   public static final int PAD = 2;
   public static final int[] GAMMA = new int[256];
   private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
   private static final Map<Fonts.Weight, Font> BASE = new EnumMap<>(Fonts.Weight.class);
   private static final Map<String, Font> SIZED = new HashMap<>();
   private static final Map<String, Font> DIGITS = new HashMap<>();
   private static final Map<String, Fonts.Run> CACHE = new LinkedHashMap<String, Fonts.Run>(512, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, Fonts.Run> eldest) {
         return this.size() > 1500;
      }
   };

   private Fonts() {
   }

   private static Font load(Fonts.Weight weight) {
      try (InputStream in = Fonts.class.getResourceAsStream("/assets/multitiers/fonts/" + weight.file)) {
         return in != null ? Font.createFont(0, in) : new Font("SansSerif", weight.ordinal() >= Fonts.Weight.SEMIBOLD.ordinal() ? 1 : 0, 12);
      } catch (Exception var6) {
         return new Font("SansSerif", weight.ordinal() >= Fonts.Weight.SEMIBOLD.ordinal() ? 1 : 0, 12);
      }
   }

   private static Font sized(Fonts.Weight weight, float px) {
      return SIZED.computeIfAbsent(weight.ordinal() + ":" + px, k -> BASE.get(weight).deriveFont(px));
   }

   public static synchronized Fonts.Run get(String s, Fonts.Weight weight, float px) {
      String key = weight.ordinal() + ":" + Math.round(px * 4.0F) + ":" + s;
      Fonts.Run run = CACHE.get(key);
      if (run == null) {
         run = render(s, sized(weight, px), digits(weight, px));
         CACHE.put(key, run);
      }

      return run;
   }

   private static Font digits(Fonts.Weight weight, float px) {
      return DIGITS.computeIfAbsent(
         weight.ordinal() + ":" + px, k -> new Font("SansSerif", weight.ordinal() >= Fonts.Weight.SEMIBOLD.ordinal() ? 1 : 0, 12).deriveFont(px)
      );
   }

   private static boolean isDigit(char ch) {
      return ch >= '0' && ch <= '9';
   }

   private static List<Entry<String, Font>> runs(String s, Font text, Font digits) {
      List<Entry<String, Font>> out = new ArrayList<>();
      int start = 0;

      for (int i = 1; i <= s.length(); i++) {
         if (i == s.length() || isDigit(s.charAt(i)) != isDigit(s.charAt(start))) {
            out.add(Map.entry(s.substring(start, i), isDigit(s.charAt(start)) ? digits : text));
            start = i;
         }
      }

      return out;
   }

   private static Fonts.Run render(String s, Font font, Font digits) {
      List<Entry<String, Font>> runs = runs(s, font, digits);
      double adv = 0.0;

      for (Entry<String, Font> r : runs) {
         adv += r.getValue().getStringBounds(r.getKey(), FRC).getWidth();
      }

      LineMetrics lm = font.getLineMetrics(s, FRC);
      float advance = (float)adv;
      int ascent = (int)Math.ceil(lm.getAscent());
      int descent = (int)Math.ceil(lm.getDescent());
      int w = (int)Math.ceil(advance) + 4;
      int h = ascent + descent + 2;
      BufferedImage img = new BufferedImage(w, h, 2);
      Graphics2D g = img.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setColor(Color.WHITE);
      float x = 2.0F;

      for (Entry<String, Font> r : runs) {
         g.setFont(r.getValue());
         g.drawString(r.getKey(), x, (float)(ascent + 1));
         x += (float)r.getValue().getStringBounds(r.getKey(), FRC).getWidth();
      }

      g.dispose();
      byte[] mask = new byte[w * h];
      int[] argb = img.getRGB(0, 0, w, h, null, 0, w);

      for (int i = 0; i < mask.length; i++) {
         mask[i] = (byte)(argb[i] >>> 24);
      }

      return new Fonts.Run(mask, w, h, ascent + 1, advance);
   }

   static {
      if (System.getProperty("java.awt.headless") == null) {
         System.setProperty("java.awt.headless", "true");
      }

      for (int i = 0; i < 256; i++) {
         GAMMA[i] = Math.round(255.0F * (float)Math.pow(i / 255.0F, 0.82));
      }

      for (Fonts.Weight w : Fonts.Weight.values()) {
         BASE.put(w, load(w));
      }
   }

   public record Run(byte[] mask, int w, int h, int baseline, float advance) {
   }

   public static enum Weight {
      REGULAR("Raleway-Regular.ttf"),
      MEDIUM("Raleway-Medium.ttf"),
      SEMIBOLD("Raleway-SemiBold.ttf"),
      BOLD("Raleway-Bold.ttf");

      final String file;

      private Weight(String file) {
         this.file = file;
      }
   }
}
