package dev.multitiers.gui;

import dev.multitiers.render.Canvas;
import dev.multitiers.render.Fonts;
import dev.multitiers.render.Icons;
import dev.multitiers.render.Img;
import dev.multitiers.render.Anim;
import dev.multitiers.tier.Labels;
import dev.multitiers.tier.PointsX;
import dev.multitiers.tier.Ranking;
import dev.multitiers.tier.TierList;
import dev.multitiers.tier.TierProfile;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.List;

/** The shareable version of a profile: one picture and one block of text. No Minecraft dependencies. */
public final class ShareArt {
   private static final int COL_W = 190;
   private static final int GAP = 10;
   private static final int PAD = 18;
   private static final int PER_ROW = 4;
   private static final int ROW_H = 17;
   private static final int HEAD_H = 46;
   private static final int TOP = 58;
   private static final int BOTTOM = 30;

   private ShareArt() {
   }

   public record Entry(TierList list, TierProfile profile, List<Ranking> rankings) {
   }

   public static List<Entry> entries(List<TiersView.Column> columns) {
      List<Entry> out = new ArrayList<>();
      if (columns != null) {
         for (TiersView.Column col : columns) {
            if (col.profile() != null) {
               List<Ranking> shown = col.profile().rankings().stream().filter(r -> col.showRetired() || !r.retired()).toList();
               if (!shown.isEmpty()) {
                  out.add(new Entry(col.list(), col.profile(), shown));
               }
            }
         }
      }

      return out;
   }

   public static String text(String name, List<Entry> entries) {
      // underscores in a name would otherwise turn into italics on Discord
      StringBuilder out = new StringBuilder("**").append(name.replace("_", "\\_")).append("**'s tiers");

      for (Entry e : entries) {
         out.append('\n').append(e.list().displayName).append(" (").append(standing(e)).append("): ");

         for (int i = 0; i < e.rankings().size(); i++) {
            Ranking r = e.rankings().get(i);
            out.append(i == 0 ? "" : ", ").append(Labels.longName(e.list().mode(r.mode()))).append(' ').append(r.label());
         }
      }

      return out.toString();
   }

   private static String standing(Entry e) {
      String rank = PointsX.rank(e.profile().overall());
      return PointsX.fmt(e.profile()) + (rank.isEmpty() ? "" : ", " + rank);
   }

   public static BufferedImage image(String name, List<Entry> entries, float scale) {
      int perRow = Math.max(2, Math.min(PER_ROW, entries.size()));
      int width = PAD * 2 + perRow * COL_W + (perRow - 1) * GAP;
      int height = TOP + BOTTOM;

      for (int i = 0; i < entries.size(); i += perRow) {
         height += rowHeight(entries, i, perRow) + GAP;
      }

      Canvas c = new Canvas(0, 0, width, height, scale);
      c.fillRRect(0, 0, width, height, 0, 0xFF1B2030, 0xFF11141E);
      c.text(name, Fonts.Weight.BOLD, 24, PAD, 31, -1);
      int y = TOP;

      for (int i = 0; i < entries.size(); i += perRow) {
         int h = rowHeight(entries, i, perRow);

         for (int j = i; j < Math.min(entries.size(), i + perRow); j++) {
            column(c, entries.get(j), PAD + (j - i) * (COL_W + GAP), y, h);
         }

         y += h + GAP;
      }

      c.text("MultiTiers", Fonts.Weight.SEMIBOLD, 11, width - PAD, height - 17, 0xFF8C93A6, 2);
      BufferedImage premultiplied = new BufferedImage(c.pw, c.ph, BufferedImage.TYPE_INT_ARGB_PRE);
      System.arraycopy(c.px, 0, ((DataBufferInt)premultiplied.getRaster().getDataBuffer()).getData(), 0, c.px.length);
      BufferedImage out = new BufferedImage(c.pw, c.ph, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = out.createGraphics();
      g.drawImage(premultiplied, 0, 0, null);
      g.dispose();
      return out;
   }

   private static int rowHeight(List<Entry> entries, int from, int perRow) {
      int rows = 0;

      for (int i = from; i < Math.min(entries.size(), from + perRow); i++) {
         rows = Math.max(rows, entries.get(i).rankings().size());
      }

      return HEAD_H + rows * ROW_H + 8;
   }

   private static void column(Canvas c, Entry e, float x, float y, float h) {
      int accent = e.list().accent;
      c.fillRRect(x, y, COL_W, h, 12, 0x14FFFFFF);
      c.fillRRect(x, y, COL_W, HEAD_H, 12, Anim.fade(accent, 0.24F), Anim.fade(accent, 0.0F));
      float tx = x + 10;
      Img logo = Icons.logo(e.list());
      if (logo != null) {
         c.image(logo, tx, y + 9, 15, 15, 1);
         tx += 20;
      }

      c.text(e.list().displayName, Fonts.Weight.BOLD, 12, tx, y + 17, accent);
      c.text(standing(e), Fonts.Weight.MEDIUM, 10.5F, x + 10, y + 33, 0xFFB9C0D4);
      float ry = y + HEAD_H + ROW_H / 2.0F;

      for (Ranking r : e.rankings()) {
         TierList.Mode mode = e.list().mode(r.mode());
         float nx = x + 10;
         Img icon = Icons.mode(e.list(), r.mode());
         if (icon != null) {
            c.image(icon, nx, ry - 6.5F, 13, 13, 1);
            nx += 18;
         }

         c.text(c.fit(Labels.longName(mode), Fonts.Weight.MEDIUM, 11, x + COL_W - 52 - nx), Fonts.Weight.MEDIUM, 11, nx, ry, 0xFFD0D5E2);
         c.text(r.label(), Fonts.Weight.SEMIBOLD, 11, x + COL_W - 10, ry, r.tier() >= 4 ? Anim.mix(r.color(), -1, 0.35F) : r.color(), 2);
         ry += ROW_H;
      }
   }
}
