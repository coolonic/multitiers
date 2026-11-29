package dev.multitiers.gui;

import dev.multitiers.render.Anim;
import dev.multitiers.render.Canvas;
import dev.multitiers.render.Fonts;
import dev.multitiers.render.Icons;
import dev.multitiers.render.Img;
import dev.multitiers.tier.Labels;
import dev.multitiers.tier.Ranking;
import dev.multitiers.tier.TierList;
import java.util.List;

/** Draws the contents of the duel card. Plain data in, pixels out, so it has no Minecraft dependencies. */
public final class DuelCardArt {
   public static final int W = 150;
   public static final int MODEL_TOP = 22;
   public static final int MODEL_H = 76;
   private static final int PAD = 9;
   private static final int ROW_H = 16;
   private static final int NAME_Y = MODEL_TOP + MODEL_H + 11;
   private static final int THEIRS_BETTER = 0xFFFF5F5F;
   private static final int YOURS_BETTER = 0xFF5BE585;
   private static final int EVEN = 0xFFFFD86B;
   private static final int MUTED = 0xFFB9C0D4;

   private DuelCardArt() {
   }

   /** One list's rankings. {@code mine} is your ranking in the kit being played, if you have one there. */
   public record Section(TierList list, List<Ranking> theirs, String kit, Ranking mine) {
      Ranking theirKit() {
         return this.kit == null ? null : this.theirs.stream().filter(r -> r.mode().equals(this.kit)).findFirst().orElse(null);
      }
   }

   public record Model(String name, List<Section> sections, String status, boolean glass) {
   }

   /** One line of the card: their tier in this kit on one list, or their best there if the kit isn't known. */
   private record Row(Section section, Ranking ranking) {
   }

   private static List<Row> rows(Model m) {
      List<Row> kit = m.sections().stream().filter(s -> s.theirKit() != null).map(s -> new Row(s, s.theirKit())).toList();
      // rankings arrive best first
      return !kit.isEmpty() ? kit : m.sections().stream().filter(s -> !s.theirs().isEmpty()).map(s -> new Row(s, s.theirs().get(0))).toList();
   }

   private static int bodyTop(Model m) {
      return NAME_Y + 28;
   }

   public static int height(Model m) {
      List<Row> rows = rows(m);
      return bodyTop(m) + (rows.isEmpty() ? 22 : rows.size() * ROW_H + 8) + 8;
   }

   public static void draw(Canvas c, Model m) {
      int h = height(m);
      if (!m.glass()) {
         c.fillRRect(0, 0, W, h, 18, 0xE6161A26, 0xF00E1119);
      }

      float mid = W / 2.0F;
      c.text("OPPONENT", Fonts.Weight.SEMIBOLD, 8.5F, mid, 13, MUTED, 1);
      c.softEllipse(mid, MODEL_TOP + MODEL_H - 2.5F, 26, 5, 0x70000000);
      c.text(c.fit(m.name(), Fonts.Weight.BOLD, 14, W - PAD * 2), Fonts.Weight.BOLD, 14, mid, NAME_Y, -1, 1);
      drawVerdict(c, m, NAME_Y + 17);

      float y = bodyTop(m);
      List<Row> rows = rows(m);
      if (rows.isEmpty()) {
         c.text(m.status(), Fonts.Weight.MEDIUM, 10, mid, y + 10, MUTED, 1);
         return;
      }

      c.fillRRect(PAD, y, W - PAD * 2, 1, 0, 0x2EFFFFFF);
      y += 4;

      for (Row row : rows) {
         TierList list = row.section().list();
         Ranking r = row.ranking();
         float cy = y + ROW_H / 2.0F;
         boolean thisKit = r.mode().equals(row.section().kit());
         if (thisKit && row.section().mine() != null) {
            c.fillRRect(PAD - 3, cy - 7, W - PAD * 2 + 6, 14, 5, Anim.fade(compare(r, row.section().mine()), 0.28F));
         }

         float x = PAD;
         Img logo = Icons.logo(list);
         if (logo != null) {
            c.image(logo, x, cy - 5.5F, 11, 11, 1);
            x += 15;
         }

         float labelW = c.textWidth(r.label(), Fonts.Weight.BOLD, 10);
         float right = W - PAD - labelW - 4;
         // outside the current kit, say which kit the tier is for
         if (!thisKit) {
            Img icon = Icons.mode(list, r.mode());
            if (icon != null) {
               right -= 12;
               c.image(icon, right + 1, cy - 5.5F, 11, 11, 1);
            }
         }

         c.text(c.fit(list.displayName, Fonts.Weight.MEDIUM, 9.5F, right - x - 3), Fonts.Weight.MEDIUM, 9.5F, x, cy, list.accent);
         c.text(r.label(), Fonts.Weight.BOLD, 10, W - PAD, cy, r.tier() >= 4 ? Anim.mix(r.color(), -1, 0.35F) : r.color(), 2);
         y += ROW_H;
      }
   }

   /** The one line that matters mid-fight: their tier in this kit against yours, on the same list. */
   private static void drawVerdict(Canvas c, Model m, float cy) {
      Section pick = null;

      for (Section s : m.sections()) {
         if (s.theirKit() != null && (pick == null || pick.mine() == null && s.mine() != null)) {
            pick = s;
         }
      }

      String text;
      int color = MUTED;
      if (pick == null) {
         boolean knownKit = m.sections().stream().anyMatch(s -> s.kit() != null);
         text = m.sections().isEmpty() ? "" : knownKit ? "No tier in this kit" : "Kit not detected";
      } else {
         String kit = Labels.shortTitle(pick.list().mode(pick.kit()));
         Ranking theirs = pick.theirKit();
         if (pick.mine() == null) {
            text = kit + ": " + theirs.label();
         } else {
            text = kit + ": " + theirs.label() + " vs your " + pick.mine().label();
            color = compare(theirs, pick.mine());
         }
      }

      c.text(c.fit(text, Fonts.Weight.SEMIBOLD, 10, W - PAD * 2), Fonts.Weight.SEMIBOLD, 10, W / 2.0F, cy, color, 1);
   }

   private static int compare(Ranking theirs, Ranking mine) {
      int diff = theirs.score() - mine.score(); // lower score is a better tier
      return diff < 0 ? THEIRS_BETTER : diff > 0 ? YOURS_BETTER : EVEN;
   }
}
