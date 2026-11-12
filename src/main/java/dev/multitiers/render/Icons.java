package dev.multitiers.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.multitiers.tier.TierList;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

public final class Icons {
   private static final String ROOT = "/assets/multitiers/";
   private static final Map<Character, String> FILES = new HashMap<>();
   private static final Map<Character, Img> LOADED = new HashMap<>();

   private Icons() {
   }

   public static Img glyph(char glyph) {
      return glyph == 0 ? null : LOADED.computeIfAbsent(glyph, g -> {
         String path = FILES.get(g);
         return path == null ? null : read(path);
      });
   }

   public static Img logo(TierList list) {
      return list.hasLogo() ? glyph(list.logoGlyph) : null;
   }

   public static Img mode(TierList list, String modeId) {
      return glyph(list.mode(modeId).glyph());
   }

   private static Img read(String path) {
      try {
         Img var4;
         try (InputStream in = Icons.class.getResourceAsStream("/assets/multitiers/" + path)) {
            if (in == null) {
               return null;
            }

            BufferedImage img = ImageIO.read(in);
            if (img == null) {
               return null;
            }

            int[] argb = img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
            var4 = new Img(img.getWidth(), img.getHeight(), argb);
         }

         return var4;
      } catch (Exception var7) {
         return null;
      }
   }

   static {
      try (InputStream in = Icons.class.getResourceAsStream("/assets/multitiers/font/icons.json")) {
         if (in != null) {
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();

            for (JsonElement p : root.getAsJsonArray("providers")) {
               JsonObject provider = p.getAsJsonObject();
               String file = provider.get("file").getAsString();
               String path = file.substring(file.indexOf(58) + 1);

               for (JsonElement chars : provider.getAsJsonArray("chars")) {
                  String s = chars.getAsString();
                  if (!s.isEmpty()) {
                     FILES.put(s.charAt(0), "textures/" + path);
                  }
               }
            }
         }
      } catch (Exception var12) {
      }
   }
}
