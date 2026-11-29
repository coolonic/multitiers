package dev.multitiers.gui;

import dev.multitiers.render.Anim;
import dev.multitiers.render.Canvas;
import dev.multitiers.render.Fonts;
import dev.multitiers.render.Icons;
import dev.multitiers.render.Img;
import dev.multitiers.tier.Labels;
import dev.multitiers.tier.Planner;
import dev.multitiers.tier.PointsX;
import dev.multitiers.tier.Predictor;
import dev.multitiers.tier.PvphqTr;
import dev.multitiers.tier.Ranking;
import dev.multitiers.tier.TierList;
import dev.multitiers.tier.TierProfile;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class TiersView {
   public static final int ACCENT = -7639809;
   public static final int TEXT = -1;
   public static final int MUTED = -7563866;
   public static final int GOOD = -10755203;
   public static final int BAD = -41121;
   private static final int GOLD = -10133;
   public static final int DESIGN_W = 880;
   public static final int DESIGN_H = 360;
   public static final float RADIUS = 18.0F;
   private static final float M = 14.0F;
   private static final float TOP_H = 30.0F;
   private static final float GAP = 10.0F;
   private static final float MODEL_W = 190.0F;
   private static final float INFO_H = 84.0F;
   private static final float MAX_COL_W = 200.0F;
   private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault());
   public TiersView.Tab tab = TiersView.Tab.PROFILE;
   public List<TiersView.Column> columns;
   public List<Predictor.Estimate> estimates = List.of();
   public Map<TierList, List<Planner.Step>> plan = Map.of();
   public String message = "";
   public int messageColor = -7563866;
   public String playerName = "";
   public String query = "";
   public int caret;
   public boolean focus;
   public boolean searching;
   public boolean glass;
   public List<TiersView.Setting> settings = List.of();
   public List<TiersView.Seg> preview = List.of();
   public Consumer<TiersView.Tab> tabSelected = t -> {};
   public Consumer<String> queryChanged = q -> {};
   public Runnable searchRequested = () -> {};
   public Runnable shareRequested = () -> {};
   private long sharedAt;
   public Supplier<String> clipboard = () -> "";
   public float x0;
   public float y0;
   public float w;
   public float h;
   public boolean hasModel;
   public float modelX;
   public float modelY;
   public float modelW;
   public float modelH;
   private TiersView.Tab prevMain = TiersView.Tab.PROFILE;
   private boolean dirty = true;
   private boolean backDirty = true;
   private boolean animating;
   private long animUntil;
   private long tabChangedAt = Anim.now();
   private int slideDir;
   private float caretX;
   private float caretY;
   private long focusSince;
   private boolean selectAll;
   /** More than this and the kit names no longer fit, so the rest go on further pages. */
   private static final int PER_PAGE = 4;
   private int page;
   private int pages = 1;
   private final Map<String, Anim.Smooth> smooth = new HashMap<>();
   private final List<TiersView.Hit> hits = new ArrayList<>();
   private float ox;
   private float oy;
   private float mouseX = -1.0F;
   private float mouseY = -1.0F;
   private String hoverId = "";

   public void layout(float x0, float y0, float w, float h) {
      this.x0 = x0;
      this.y0 = y0;
      this.w = w;
      this.h = h;
      this.invalidate();
      this.markBack();
   }

   public void invalidate() {
      this.dirty = true;
   }

   public void markBack() {
      this.backDirty = true;
   }

   public boolean needsBack() {
      return this.backDirty;
   }

   public void setTab(TiersView.Tab t) {
      if (t != this.tab) {
         this.slideDir = t.ordinal() > this.tab.ordinal() ? 1 : -1;
         if (this.tab == TiersView.Tab.PROFILE || this.tab == TiersView.Tab.LOOKUP) {
            this.prevMain = this.tab;
         }

         this.tab = t;
         this.tabChangedAt = Anim.now();
         this.animUntil = this.tabChangedAt + 800L;
         this.page = 0;
         this.invalidate();
         this.markBack();
      }
   }

   public boolean needsRedraw() {
      return this.dirty || this.animating || Anim.now() < this.animUntil;
   }

   public boolean caretVisible() {
      return this.focus && this.phase() == 0;
   }

   public float caretX() {
      return this.caretX;
   }

   public float caretY() {
      return this.caretY;
   }

   private int phase() {
      return (int)((Anim.now() - this.focusSince) / 530L & 1L);
   }

   public float cardX() {
      return this.x0 + this.w - 14.0F - 190.0F;
   }

   public float cardY() {
      return this.contentY();
   }

   public float cardW() {
      return 190.0F;
   }

   public float cardH() {
      return this.contentH();
   }

   private float contentY() {
      return this.y0 + 14.0F + 30.0F + 10.0F;
   }

   private float contentH() {
      return this.y0 + this.h - 14.0F - this.contentY();
   }

   private float leftX() {
      return this.x0 + 14.0F;
   }

   private float leftW() {
      return this.cardX() - 10.0F - this.leftX();
   }

   public void drawChrome(Canvas c) {
      float x = this.x0;
      float y = this.y0;
      c.shadow(x, y, this.w, this.h, 18.0F, 26.0F, 0xC0000000, 9.0F);
      if (!this.glass) {
         c.fillRRect(x, y, this.w, this.h, 18.0F, -1609690856, -955445226);
         c.fillRRect(x, y, this.w, this.h * 0.55F, 18.0F, 654311423, 16777215);
      }
   }

   public void drawBack(Canvas c) {
      this.backDirty = false;
      if (this.tab == TiersView.Tab.PROFILE || this.tab == TiersView.Tab.LOOKUP) {
         float x = this.cardX();
         float y = this.cardY();
         float w = this.cardW();
         float h = this.cardH();
         this.card(c, x, y, w, h, 14.0F);
         if (this.hasModel) {
            float mcx = this.modelX + this.modelW / 2.0F;
            float mcy = this.modelY + this.modelH / 2.0F;

            for (int i = 6; i >= 1; i--) {
               c.fillCircle(mcx, mcy, this.modelW * (0.2F + 0.06F * i), Anim.fade(-7639809, 0.035F));
            }

            // under the feet, which sit a little above the bottom of the model's box
            c.softEllipse(mcx, this.modelY + this.modelH - 7.0F, this.modelW * 0.36F, 7.0F, 0x70000000);
         }

         float cx = x + w / 2.0F;
         if (!this.playerName.isEmpty()) {
            boolean own = this.tab == TiersView.Tab.PROFILE;
            String n = c.fit(own ? "Welcome " + this.playerName : this.playerName, Fonts.Weight.BOLD, 13.5F, w - 16.0F);
            c.text(n, Fonts.Weight.BOLD, 13.5F, cx, y + h - 50.0F, -1, 1);
            String best = this.bestLine();
            if (best != null) {
               String line = (own ? "Your best: " : "Best: ") + best;
               c.text(c.fit(line, Fonts.Weight.MEDIUM, 10.5F, w - 20.0F), Fonts.Weight.MEDIUM, 10.5F, cx, y + h - 32.0F, 0xFFC4CADA, 1);
            }

            TierProfile top = this.topProfile();
            if (top != null) {
               c.text(c.fit(top.title(), Fonts.Weight.BOLD, 12.0F, w - 20.0F), Fonts.Weight.BOLD, 12.0F, cx, y + h - 15.0F, top.titleColor(), 1);
            }
         } else {
            c.text("No player", Fonts.Weight.MEDIUM, 11.5F, cx, y + h / 2.0F, -7563866, 1);
         }
      }
   }

   /** The list where this player holds their highest title. Points aren't comparable across lists, so they aren't added up. */
   private TierProfile topProfile() {
      TierProfile top = null;
      if (this.columns != null) {
         for (TiersView.Column col : this.columns) {
            TierProfile p = col.profile();
            if (p != null && !p.rankings().isEmpty() && (top == null || p.titleLevel() > top.titleLevel())) {
               top = p;
            }
         }
      }

      return top;
   }

   /** -1 until there's a ranked profile to judge by. */
   public int titleLevel() {
      TierProfile top = this.topProfile();
      return top == null ? -1 : top.titleLevel();
   }

   private String bestLine() {
      if (this.columns == null) {
         return null;
      }

      Ranking best = null;
      TierList bestList = null;

      for (TiersView.Column col : this.columns) {
         if (col.profile() != null) {
            for (Ranking r : col.profile().rankings()) {
               if (!r.retired() && (best == null || r.score() < best.score())) {
                  best = r;
                  bestList = col.list();
               }
            }
         }
      }

      return best == null ? null : best.label() + " " + Labels.longName(bestList.mode(best.mode()));
   }

   private void card(Canvas c, float x, float y, float w, float h, float r) {
      c.fillRRect(x, y, w, h, r, Anim.fade(-1, 0.115F), Anim.fade(-1, 0.05F));
      c.fillRRect(x + 1.0F, y + 1.0F, w - 2.0F, Math.min(34.0F, h * 0.4F), r - 1.0F, Anim.fade(-1, 0.07F), Anim.fade(-1, 0.0F));
   }

   public void drawUi(Canvas c, float mx, float my) {
      this.animating = false;
      this.hits.clear();
      this.ox = 0.0F;
      this.oy = 0.0F;
      this.mouseX = mx;
      this.mouseY = my;
      this.drawTopBar(c);
      float slide = Anim.OUT_EXPO.apply(Anim.clamp01((float)(Anim.now() - this.tabChangedAt) / 380.0F));
      float slideX = (1.0F - slide) * 20.0F * this.slideDir;
      float cx = this.leftX();
      float cy = this.contentY();
      float ch = this.contentH();
      c.save();
      c.clip(cx - 2.0F, cy - 6.0F, this.w - 28.0F + 4.0F, ch + 12.0F);
      c.translate(slideX, 0.0F);
      this.ox = slideX;
      if (this.tab == TiersView.Tab.SETTINGS) {
         this.drawSettings(c, cx, cy, this.w - 28.0F, ch);
      } else if (this.tab == TiersView.Tab.PLANNER) {
         this.drawPlanner(c, cx, cy, this.w - 28.0F, ch);
      } else {
         this.drawResults(c, cx, cy, this.leftW(), ch);
      }

      c.restore();
      this.ox = 0.0F;
      this.oy = 0.0F;
      this.dirty = false;
   }

   private void drawTopBar(Canvas c) {
      float y = this.y0 + 14.0F;
      float right = this.x0 + this.w - 14.0F;
      float sw = 82.0F;
      float bx = right - sw;
      boolean inSettings = this.tab == TiersView.Tab.SETTINGS;
      this.button(
         c, "settings", "Settings", bx, y, sw, 30.0F, inSettings, true, () -> this.tabSelected.accept(inSettings ? this.prevMain : TiersView.Tab.SETTINGS)
      );
      right = bx - 8.0F;
      float pw = 78.0F;
      bx = right - pw;
      boolean inPlanner = this.tab == TiersView.Tab.PLANNER;
      this.button(
         c, "planner", "Planner", bx, y, pw, 30.0F, inPlanner, true, () -> this.tabSelected.accept(inPlanner ? this.prevMain : TiersView.Tab.PLANNER)
      );
      right = bx - 8.0F;
      if (this.tab != TiersView.Tab.PROFILE) {
         float yw = 96.0F;
         bx = right - yw;
         this.button(c, "home", "Your Tiers", bx, y, yw, 30.0F, false, true, () -> this.tabSelected.accept(TiersView.Tab.PROFILE));
         right = bx - 8.0F;
      }

      if ((this.tab == TiersView.Tab.PROFILE || this.tab == TiersView.Tab.LOOKUP) && !ShareArt.entries(this.columns).isEmpty()) {
         boolean done = Anim.now() - this.sharedAt < 2500L;
         float shw = done ? 96.0F : 68.0F;
         bx = right - shw;
         this.button(c, "share", done ? "Shared" : "Share", bx, y, shw, 30.0F, done, true, this.shareRequested);
         right = bx - 8.0F;
      }

      float bw = 74.0F;
      bx = right - bw;
      this.button(c, "search", "Search", bx, y, bw, 30.0F, false, !this.searching, this.searchRequested);
      right = bx - 8.0F;
      this.drawField(c, this.x0 + 14.0F, y, right - (this.x0 + 14.0F), 30.0F);
   }

   private void button(Canvas c, String id, String label, float x, float y, float w, float h, boolean active, boolean enabled, Runnable click) {
      if (enabled) {
         this.hit(x, y, w, h, id, click, null);
      }

      float hv = this.sm("h:" + id, enabled && this.hoverId.equals(id) ? 1.0F : 0.0F, 50.0F);
      float on = this.sm("on:" + id, active ? 1.0F : 0.0F, 60.0F);
      float r = h / 2.0F;
      int accent = -7639809;
      c.fillRRect(
         x,
         y,
         w,
         h,
         r,
         Anim.mix(Anim.fade(-1, 0.1F + 0.07F * hv), Anim.fade(accent, 0.45F), on),
         Anim.mix(Anim.fade(-1, 0.045F + 0.05F * hv), Anim.fade(accent, 0.26F), on)
      );
      c.text(label, Fonts.Weight.SEMIBOLD, 11.5F, x + w / 2.0F, y + h / 2.0F, enabled ? -1 : -7563866, 1);
   }

   private void drawField(Canvas c, float x, float y, float w, float h) {
      float focusV = this.sm("focus", this.focus ? 1.0F : 0.0F, 70.0F);
      float r = h / 2.0F;
      c.fillRRect(
         x,
         y,
         w,
         h,
         r,
         Anim.mix(Anim.fade(-1, 0.07F), Anim.fade(-16777216, 0.34F), focusV),
         Anim.mix(Anim.fade(-1, 0.035F), Anim.fade(-16777216, 0.26F), focusV)
      );
      this.hit(x, y, w, h, "field", () -> {
         if (!this.focus) {
            this.focusSince = Anim.now();
         }

         this.focus = true;
         this.invalidate();
      }, null);
      float tx = x + 15.0F;
      float cy = y + h / 2.0F;
      if (this.query.isEmpty()) {
         c.text("Search a player...", Fonts.Weight.MEDIUM, 11.5F, tx, cy, -7563866);
      } else {
         if (this.selectAll && this.focus) {
            float sw = c.textWidth(this.query, Fonts.Weight.MEDIUM, 11.5F);
            c.fillRRect(tx - 2.0F, cy - 8.0F, sw + 4.0F, 16.0F, 4.0F, Anim.fade(-7639809, 0.4F));
         }

         c.text(this.query, Fonts.Weight.MEDIUM, 11.5F, tx, cy, -1);
      }

      int cp = Math.min(this.caret, this.query.length());
      this.caretX = tx + c.textWidth(this.query.substring(0, cp), Fonts.Weight.MEDIUM, 11.5F);
      this.caretY = cy;
   }

   private void drawResults(Canvas c, float x, float y, float w, float h) {
      List<TiersView.Column> tiered = new ArrayList<>();
      if (this.columns != null) {
         for (TiersView.Column col : this.columns) {
            if (isTiered(col)) {
               tiered.add(col);
            }
         }
      }

      if (this.columns == null) {
         this.drawMessage(c, x, y, w, h, this.message, this.messageColor);
      } else if (tiered.isEmpty()) {
         boolean loading = false;
         boolean error = false;

         for (TiersView.Column col : this.columns) {
            loading |= col.state() == TiersView.State.LOADING;
            error |= col.state() == TiersView.State.ERROR;
         }

         String msg = loading ? "Loading tiers..." : (error ? "Tier lists are unavailable right now" : "Not ranked on any tier list yet");
         this.drawMessage(c, x, y, w, h, msg, error && !loading ? -41121 : -7563866);
      } else {
         List<String> failed = new ArrayList<>();

         for (TiersView.Column col : this.columns) {
            if (col.state() == TiersView.State.ERROR) {
               failed.add(col.list().displayName);
            }
         }

         float colH = h - 84.0F - 10.0F;
         this.pages = (tiered.size() + PER_PAGE - 1) / PER_PAGE;
         this.page = Math.min(this.page, this.pages - 1);
         float noteH = failed.isEmpty() && this.pages == 1 ? 0.0F : 18.0F;
         int from = this.page * PER_PAGE;
         this.drawColumns(c, tiered.subList(from, Math.min(tiered.size(), from + PER_PAGE)), x, y, w, colH - noteH);
         float noteY = y + colH - 7.0F;
         float room = w;
         if (this.pages > 1) {
            this.button(c, "next", ">", x + w - 24.0F, noteY - 8.0F, 24.0F, 16.0F, false, true, () -> this.turnPage(1));
            String count = this.page + 1 + " / " + this.pages;
            c.text(count, Fonts.Weight.SEMIBOLD, 10.0F, x + w - 44.0F, noteY, -1, 1);
            this.button(c, "prev", "<", x + w - 88.0F, noteY - 8.0F, 24.0F, 16.0F, false, true, () -> this.turnPage(-1));
            room = w - 100.0F;
         }

         if (!failed.isEmpty()) {
            String note = "Unavailable right now: " + String.join(", ", failed);
            c.text(c.fit(note, Fonts.Weight.MEDIUM, 10.5F, room), Fonts.Weight.MEDIUM, 10.5F, x + 2.0F, noteY, -41121);
         }

         this.drawInfo(c, x, y + colH + 10.0F, w, 84.0F);
      }
   }

   private static boolean isTiered(TiersView.Column col) {
      return col.profile() != null && !col.profile().rankings().isEmpty();
   }

   private void drawColumns(Canvas c, List<TiersView.Column> cols, float x, float y, float w, float h) {
      int n = cols.size();
      float gap = 8.0F;
      float cw = Math.min(200.0F, (w - gap * (n - 1)) / n);
      float cx = x;

      for (int i = 0; i < n; i++) {
         float rise = Anim.OUT_CUBIC.apply(Anim.clamp01((float)(Anim.now() - this.tabChangedAt - 70L * i) / 420.0F));
         float dy = (1.0F - rise) * 16.0F;
         this.oy += dy;
         c.translate(0.0F, dy);
         this.drawColumn(c, i, cols.get(i), cx, y, cw, h);
         c.translate(0.0F, -dy);
         this.oy -= dy;
         cx += cw + gap;
      }
   }

   private void drawColumn(Canvas c, int index, TiersView.Column col, float x, float y, float w, float h) {
      TierList list = col.list();
      TierProfile profile = col.profile();
      int accent = list.accent;
      this.card(c, x, y, w, h, 12.0F);
      c.fillRRect(x, y, w, 46.0F, 12.0F, Anim.fade(accent, 0.24F), Anim.fade(accent, 0.0F));
      c.save();
      c.clip(x + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F);
      float hy = y + 18.0F;
      Img logo = Icons.logo(list);
      float nameX = x + 10.0F;
      if (logo != null) {
         c.image(logo, nameX, hy - 7.5F, 15.0F, 15.0F, 1.0F);
         nameX += 20.0F;
      }

      String shown = c.fit(list.displayName, Fonts.Weight.BOLD, 11.5F, x + w - 8.0F - nameX);
      c.text(shown, Fonts.Weight.BOLD, 11.5F, nameX, hy, accent);
      if (!shown.equals(list.displayName) || !col.enabled()) {
         String full = col.enabled() ? list.displayName : list.displayName + " (hidden from nametags, enable in Settings)";
         this.hit(x, y, w, 30.0F, "head:" + index, null, () -> new TiersView.Tip(List.of(new TiersView.Line(full, accent, true))));
      }

      String standing = c.fit(profile.title(), Fonts.Weight.BOLD, 11.0F, w - 20.0F);
      c.text(standing, Fonts.Weight.BOLD, 11.0F, x + 10.0F, y + 36.0F, profile.titleColor());
      float ry = y + 51.0F;
      float lx = x + 10.0F;
      String rank = PointsX.rank(profile.overall());
      if (!rank.isEmpty()) {
         lx += c.text(rank, Fonts.Weight.BOLD, 11.0F, lx, ry, -10133) + 7.0F;
      }

      String region = profile.region();
      float regionW = region == null ? 0.0F : c.textWidth(region, Fonts.Weight.BOLD, 10.0F);
      String pts = PointsX.fmt(profile);
      if (lx + c.textWidth(pts, Fonts.Weight.SEMIBOLD, 10.5F) <= x + w - 10.0F) {
         lx += c.text(pts, Fonts.Weight.SEMIBOLD, 10.5F, lx, ry, profile.titleColor()) + 7.0F;
      }

      if (region != null && !region.isEmpty() && lx + regionW <= x + w - 10.0F) {
         c.text(region, Fonts.Weight.BOLD, 10.0F, x + w - 10.0F, ry, profile.regionColor(), 2);
      }

      c.fillRRect(x + 11.0F, y + 61.0F, w - 22.0F, 1.0F, 0.0F, 587202559);
      List<Ranking> rankings = profile.rankings();
      float rowsTop = y + 68.0F;
      float rowH = Math.max(13.0F, Math.min(19.0F, (y + h - 8.0F - rowsTop) / rankings.size()));
      float icon = Math.min(rowH - 3.0F, 15.0F);

      // kits that don't fit are listed on hover instead of being cut off
      int space = (int)((y + h - 8.0F - rowsTop) / rowH);
      int visible = rankings.size() <= space ? rankings.size() : space - 1;
      if (visible < rankings.size()) {
         float top = rowsTop + visible * rowH;
         List<Ranking> rest = rankings.subList(visible, rankings.size());
         c.text("+" + rest.size() + " more", Fonts.Weight.SEMIBOLD, 10.0F, x + w / 2.0F, top + rowH / 2.0F, -7563866, 1);
         this.hit(x + 5.0F, top, w - 10.0F, rowH, "more:" + index, null, () -> new TiersView.Tip(
            rest.stream().map(r -> new TiersView.Line(Labels.longName(list.mode(r.mode())) + "  " + r.label(), r.color(), false)).toList()
         ));
      }

      for (int i = 0; i < visible; i++) {
         Ranking r = rankings.get(i);
         TierList.Mode mode = list.mode(r.mode());
         boolean dim = !col.showRetired() && r.retired();
         float top = rowsTop + i * rowH;
         float mid = top + rowH / 2.0F;
         String rid = "row:" + index + ":" + r.mode();
         this.hit(x + 5.0F, top, w - 10.0F, rowH, rid, null, () -> this.rankingTip(list, mode, r));
         float hv = this.sm("h:" + rid, this.hoverId.equals(rid) ? 1.0F : 0.0F, 45.0F);
         if (hv > 0.01F) {
            c.fillRRect(x + 5.0F, top, w - 10.0F, rowH, 6.0F, Anim.fade(-1, 0.13F * hv));
         }

         String label = r.label();
         float labelW = c.textWidth(label, Fonts.Weight.SEMIBOLD, 11.0F);
         c.text(label, Fonts.Weight.SEMIBOLD, 11.0F, x + w - 10.0F, mid, dim ? -10854288 : r.tier() >= 4 ? Anim.mix(r.color(), -1, 0.35F) : r.color(), 2);
         Img img = Icons.mode(list, r.mode());
         float tx = x + 10.0F;
         if (img != null) {
            c.image(img, tx, mid - icon / 2.0F, icon, icon, dim ? 0.45F : 1.0F);
            tx += icon + 5.0F;
         }

         float room = x + w - 10.0F - labelW - 5.0F - tx;
         // PVPHQ is the one list that says how far along each kit is towards its next tier
         PvphqTr.Progress progress = list == TierList.PVPHQ ? PvphqTr.progress(this.playerName, r.mode()) : null;
         if (progress != null) {
            float meterW = 24.0F;
            // a fixed slot for the label keeps the meters in one column
            float meterX = x + w - 10.0F - 28.0F - meterW;
            c.fillRRect(meterX, mid - 1.5F, meterW, 3.0F, 1.5F, Anim.fade(-1, 0.16F));
            if (progress.fraction() > 0.0F) {
               int fill = progress.series() == null ? accent : -10133;
               c.fillRRect(meterX, mid - 1.5F, Math.max(3.0F, meterW * progress.fraction()), 3.0F, 1.5F, fill);
            }

            room = meterX - 5.0F - tx;
         }

         String title = Labels.shortTitle(mode);
         String name = null;
         if (c.textWidth(Labels.longName(mode), Fonts.Weight.MEDIUM, 11.0F) <= room) {
            name = Labels.longName(mode);
         } else if (c.textWidth(mode.title(), Fonts.Weight.MEDIUM, 11.0F) <= room) {
            name = mode.title();
         } else if (c.textWidth(title, Fonts.Weight.MEDIUM, 11.0F) <= room) {
            name = title;
         } else {
            String ab = abbr(title);
            if (title.contains(" ") && c.textWidth(ab, Fonts.Weight.MEDIUM, 11.0F) <= room) {
               name = ab;
            } else if (room >= 24.0F) {
               name = c.fit(title, Fonts.Weight.MEDIUM, 11.0F, room);
            } else if (c.textWidth(ab, Fonts.Weight.MEDIUM, 11.0F) <= room) {
               name = ab;
            }
         }

         if (name != null) {
            c.text(name, Fonts.Weight.MEDIUM, 11.0F, tx, mid, dim ? -10854288 : -3090978);
         }
      }

      c.restore();
   }

   private static String kitName(Canvas c, TierList.Mode mode, float size, float room) {
      for (String name : new String[]{Labels.longName(mode), mode.title()}) {
         if (c.textWidth(name, Fonts.Weight.SEMIBOLD, size) <= room) {
            return name;
         }
      }

      return c.fit(Labels.shortTitle(mode), Fonts.Weight.SEMIBOLD, size, room);
   }

   private static String abbr(String title) {
      return Labels.abbr(title);
   }

   private void drawInfo(Canvas c, float x, float y, float w, float h) {
      this.card(c, x, y, w, h, 12.0F);
      c.text("TIER PREDICTOR", Fonts.Weight.SEMIBOLD, 9.0F, x + 12.0F, y + 12.0F, Anim.fade(-7563866, 0.95F));
      c.text("estimates, not official", Fonts.Weight.MEDIUM, 9.0F, x + w - 12.0F, y + 12.0F, Anim.fade(-7563866, 0.8F), 2);
      if (this.estimates.isEmpty()) {
         this.drawWrapped(
            c,
            this.hasDates()
               ? "No estimate. It needs a tier at least 2 months old and a newer, related one that differs."
               : "No estimate. These lists don't say when the tiers were attained.",
            x + w / 2.0F,
            y + h / 2.0F + 6.0F,
            w - 60.0F,
            -7563866
         );
      } else {
         int shown = Math.min(3, this.estimates.size());
         float gap = 8.0F;
         float cw = (w - 24.0F - gap * (shown - 1)) / shown;
         float cy = y + 22.0F;
         float ch = h - 22.0F - 10.0F;

         for (int i = 0; i < shown; i++) {
            this.drawEstimate(c, i, this.estimates.get(i), x + 12.0F + i * (cw + gap), cy, cw, ch);
         }
      }
   }

   private boolean hasDates() {
      return this.columns != null
         && this.columns.stream().anyMatch(col -> col.profile() != null && col.profile().rankings().stream().anyMatch(r -> r.attained() > 0L));
   }

   private void drawEstimate(Canvas c, int index, Predictor.Estimate e, float x, float y, float w, float h) {
      String id = "est:" + index;
      this.hit(x, y, w, h, id, null, () -> this.estimateTip(e));
      float hv = this.sm("h:" + id, this.hoverId.equals(id) ? 1.0F : 0.0F, 50.0F);
      c.fillRRect(x, y, w, h, 9.0F, Anim.fade(-1, 0.07F + 0.06F * hv), Anim.fade(-1, 0.035F + 0.04F * hv));
      float r1 = y + h * 0.3F;
      float r2 = y + h * 0.72F;
      float tx = x + 9.0F;
      Img img = Icons.mode(e.list(), e.base().mode());
      if (img != null) {
         c.image(img, tx, r1 - 6.5F, 13.0F, 13.0F, 1.0F);
         tx += 17.0F;
      }

      String age = e.months() + " mo ago";
      float ageW = c.textWidth(age, Fonts.Weight.MEDIUM, 9.5F);
      c.text(age, Fonts.Weight.MEDIUM, 9.5F, x + w - 9.0F, r1, -7563866, 2);
      c.text(kitName(c, e.mode(), 11.0F, x + w - 9.0F - ageW - 6.0F - tx), Fonts.Weight.SEMIBOLD, 11.0F, tx, r1, -1);
      float px = x + 10.0F;
      px += c.text(e.base().label(), Fonts.Weight.SEMIBOLD, 12.0F, px, r2, Anim.mix(e.base().color(), -1, 0.35F)) + 6.0F;
      px += c.text(">", Fonts.Weight.BOLD, 11.0F, px, r2, -7563866) + 6.0F;
      String est = "~" + e.label();
      float ew = c.textWidth(est, Fonts.Weight.BOLD, 12.0F) + 14.0F;
      c.fillRRect(px, r2 - 9.0F, ew, 18.0F, 6.0F, Anim.fade(e.color(), 0.4F));
      c.text(est, Fonts.Weight.BOLD, 12.0F, px + ew / 2.0F, r2, Anim.mix(e.color(), -1, 0.45F), 1);

      for (int i = 0; i < 3; i++) {
         c.fillCircle(x + w - 12.0F - (2 - i) * 7.0F, r2, 2.1F, i < e.confidence() ? Anim.fade(-10133, 0.95F) : Anim.fade(-1, 0.2F));
      }
   }

   private TiersView.Tip estimateTip(Predictor.Estimate e) {
      List<TiersView.Line> lines = new ArrayList<>();
      lines.add(new TiersView.Line(e.list().displayName + " " + e.mode().title(), e.list().accent, true));
      lines.add(new TiersView.Line("Attained " + e.months() + " months ago: " + e.base().label(), e.base().color(), false));
      lines.add(new TiersView.Line("Estimated now: ~" + e.label(), e.color(), true));
      TierList.Mode am = e.anchorList().mode(e.anchor().mode());
      lines.add(
         new TiersView.Line("Because " + am.title() + " " + e.anchor().label() + " (" + e.anchorList().displayName + ") was attained more recently.", -1, false)
      );
      String conf = e.confidence() >= 3 ? "high" : (e.confidence() == 2 ? "medium" : "low");
      lines.add(new TiersView.Line("Confidence: " + conf, -7563866, false));
      lines.add(new TiersView.Line("A guess from tier age and related kits. It never changes a real tier.", -7563866, false));
      return new TiersView.Tip(lines);
   }

   private Predictor.Estimate estimateFor(TierList list, String mode) {
      for (Predictor.Estimate e : this.estimates) {
         if (e.list() == list && e.base().mode().equals(mode)) {
            return e;
         }
      }

      return null;
   }

   private TiersView.Tip rankingTip(TierList list, TierList.Mode mode, Ranking r) {
      List<TiersView.Line> lines = new ArrayList<>();
      lines.add(new TiersView.Line(list.displayName + " " + Labels.longName(mode), list.accent, true));
      String tierName = (r.pos() == 0 ? "High" : (r.pos() == 2 ? "Mid" : "Low")) + " Tier " + r.tier();
      lines.add(new TiersView.Line(r.retired() ? "Retired " + tierName : tierName, r.color(), false));
      if (r.hasPeak()) {
         lines.add(new TiersView.Line("Peak: " + r.peakLabel(), r.peakColor(), false));
      }

      lines.add(new TiersView.Line(Labels.pointsLine(r, list), -7563866, false));
      if (r.attained() > 0L) {
         lines.add(new TiersView.Line("Attained: " + DATE.format(Instant.ofEpochSecond(r.attained())), -7563866, false));
      }

      Predictor.Estimate est = this.estimateFor(list, r.mode());
      if (est != null) {
         lines.add(new TiersView.Line("Estimated now: ~" + est.label(), est.color(), true));
      }

      PvphqTr.addLines(lines, this.playerName, list, mode);
      return new TiersView.Tip(lines);
   }

   private void drawMessage(Canvas c, float x, float y, float w, float h, String text, int color) {
      this.drawWrapped(c, text, x + w / 2.0F, y + h / 2.0F, w - 40.0F, color);
   }

   private void drawWrapped(Canvas c, String text, float cx, float cy, float maxW, int color) {
      List<String> lines = wrap(c, text, Fonts.Weight.MEDIUM, 11.5F, maxW);
      float lh = 15.0F;
      float top = cy - lines.size() * lh / 2.0F + lh / 2.0F;

      for (int i = 0; i < lines.size(); i++) {
         c.text(lines.get(i), Fonts.Weight.MEDIUM, 11.5F, cx, top + i * lh, color, 1);
      }
   }

   static List<String> wrap(Canvas c, String text, Fonts.Weight weight, float size, float maxW) {
      List<String> out = new ArrayList<>();

      for (String para : text.split("\n")) {
         StringBuilder line = new StringBuilder();

         for (String word : para.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && c.textWidth(next, weight, size) > maxW) {
               out.add(line.toString());
               line = new StringBuilder(word);
            } else {
               line = new StringBuilder(next);
            }
         }

         out.add(line.toString());
      }

      return out;
   }

   /** One column per list: the next test worth taking in each kit, and what it would add. */
   private void drawPlanner(Canvas c, float x, float y, float w, float h) {
      List<TiersView.Column> cols = new ArrayList<>();
      if (this.columns != null) {
         for (TiersView.Column col : this.columns) {
            if (!this.plan.getOrDefault(col.list(), List.of()).isEmpty()) {
               cols.add(col);
            }
         }
      }

      if (cols.isEmpty()) {
         boolean loading = this.columns == null || this.columns.stream().anyMatch(col -> col.state() == TiersView.State.LOADING);
         this.drawMessage(
            c, x, y, w, h, loading ? "Loading your tiers..." : "Nothing to plan yet. Get tested in a kit and it shows up here.", -7563866
         );
         return;
      }

      c.text("Next test in each kit, and the points it adds to that list", Fonts.Weight.SEMIBOLD, 11.5F, x + 2.0F, y + 7.0F, -1);
      c.text("green = you already hold that tier on another list", Fonts.Weight.MEDIUM, 10.0F, x + w - 2.0F, y + 7.0F, -10755203, 2);
      float top = y + 20.0F;
      float colH = h - 20.0F;
      float gap = 8.0F;
      float cw = Math.min(200.0F, (w - gap * (cols.size() - 1)) / cols.size());

      for (int i = 0; i < cols.size(); i++) {
         TierList list = cols.get(i).list();
         TierProfile profile = cols.get(i).profile();
         float cx = x + i * (cw + gap);
         this.card(c, cx, top, cw, colH, 12.0F);
         c.fillRRect(cx, top, cw, 46.0F, 12.0F, Anim.fade(list.accent, 0.22F), Anim.fade(list.accent, 0.0F));
         float nameX = cx + 10.0F;
         Img logo = Icons.logo(list);
         if (logo != null) {
            c.image(logo, nameX, top + 9.0F, 14.0F, 14.0F, 1.0F);
            nameX += 18.0F;
         }

         c.text(c.fit(list.displayName, Fonts.Weight.BOLD, 11.5F, cx + cw - 8.0F - nameX), Fonts.Weight.BOLD, 11.5F, nameX, top + 16.0F, list.accent);
         String now = profile == null || profile.rankings().isEmpty() ? "unranked" : PointsX.fmt(profile) + " now";
         c.text(c.fit(now, Fonts.Weight.MEDIUM, 10.0F, cw - 20.0F), Fonts.Weight.MEDIUM, 10.0F, cx + 10.0F, top + 32.0F, -7563866);
         List<Planner.Step> steps = this.plan.get(list);
         float rowH = 34.0F;
         int rows = Math.min(steps.size(), (int)((colH - 46.0F) / rowH));

         for (int j = 0; j < rows; j++) {
            this.drawStep(c, i + ":" + j, steps.get(j), cx + 5.0F, top + 42.0F + j * rowH, cw - 10.0F, rowH - 3.0F);
         }
      }
   }

   private void drawStep(Canvas c, String key, Planner.Step s, float x, float y, float w, float h) {
      String id = "step:" + key;
      this.hit(x, y, w, h, id, null, () -> this.stepTip(s));
      float hv = this.sm("h:" + id, this.hoverId.equals(id) ? 1.0F : 0.0F, 50.0F);
      // no tiles: rows are told apart by spacing, and reachable ones by their green name
      if (hv > 0.01F) {
         c.fillRRect(x, y, w, h, 7.0F, Anim.fade(-1, 0.09F * hv));
      }

      if (s.withinReach()) {
      }

      float tx = x + 5.0F;
      Img img = Icons.mode(s.list(), s.mode());
      if (img != null) {
         c.image(img, tx, y + 4.0F, 12.0F, 12.0F, 1.0F);
         tx += 15.0F;
      }

      String gain = "+" + number(s.gain());
      float gw = c.text(gain, Fonts.Weight.BOLD, 11.0F, x + w - 5.0F, y + 10.0F, -10133, 2);
      c.text(kitName(c, s.list().mode(s.mode()), 10.0F, x + w - 8.0F - gw - tx), Fonts.Weight.SEMIBOLD, 10.0F, tx, y + 10.0F, s.withinReach() ? -10755203 : -1);
      float lx = x + 5.0F;
      String from = s.current() == null ? "new" : s.current().label();
      lx += c.text(from, Fonts.Weight.MEDIUM, 9.5F, lx, y + 23.0F, -7563866) + 4.0F;
      lx += c.text(">", Fonts.Weight.BOLD, 9.5F, lx, y + 23.0F, -7563866) + 4.0F;
      c.text(s.target().label(), Fonts.Weight.BOLD, 10.0F, lx, y + 23.0F, s.target().color());
   }

   private static String number(double value) {
      return value == Math.rint(value) ? String.valueOf((long)value) : String.valueOf(Math.round(value * 10.0) / 10.0);
   }

   private TiersView.Tip stepTip(Planner.Step s) {
      List<TiersView.Line> lines = new ArrayList<>();
      TierList list = s.list();
      lines.add(new TiersView.Line(list.displayName + " " + list.mode(s.mode()).title(), list.accent, true));
      String from = s.current() == null ? "Not ranked" : "Counts now: " + s.current().label();
      lines.add(new TiersView.Line(from, -7563866, false));
      lines.add(new TiersView.Line("Reaching " + s.target().label() + " adds " + number(s.gain()) + " points", s.target().color(), true));
      if (s.withinReach()) {
         lines.add(new TiersView.Line("You hold " + s.proof().label() + " on " + s.proofList().displayName + ".", -10755203, false));
         lines.add(new TiersView.Line("Lists test differently, so it's no guarantee.", -7563866, false));
      }

      if (list == TierList.MCPVP) {
         lines.add(new TiersView.Line("Only your best 9 kits count here.", -7563866, false));
      }

      return new TiersView.Tip(lines);
   }

   public void shared() {
      this.sharedAt = Anim.now();
      // keep repainting until the button has changed back
      this.animUntil = this.sharedAt + 2600L;
      this.invalidate();
   }

   public boolean charTyped(char ch) {
      if (!this.focus) {
         return false;
      }

      if (ch < 128 && (Character.isLetterOrDigit(ch) || ch == '_')) {
         if (this.selectAll) {
            this.query = "";
            this.caret = 0;
            this.selectAll = false;
         }

         if (this.query.length() < 16) {
            this.query = this.query.substring(0, this.caret) + ch + this.query.substring(this.caret);
            this.caret++;
            this.queryChanged.accept(this.query);
         }

         this.resetBlink();
         return true;
      } else {
         return true;
      }
   }

   public boolean keyPressed(int key, boolean ctrl) {
      if (!this.focus) {
         return false;
      }

      switch (key) {
         case 65:
            if (!ctrl) {
               return false;
            }

            this.selectAll = true;
            break;
         case 86:
            if (!ctrl) {
               return false;
            }

            for (char ch : this.clipboard.get().toCharArray()) {
               this.charTyped(ch);
            }
            break;
         case 257:
         case 335:
            this.searchRequested.run();
            break;
         case 259:
            if (this.selectAll) {
               this.setQuery("");
            } else if (this.caret > 0) {
               this.setQuery(this.query.substring(0, this.caret - 1) + this.query.substring(this.caret), this.caret - 1);
            }
            break;
         case 261:
            if (this.selectAll) {
               this.setQuery("");
            } else if (this.caret < this.query.length()) {
               this.setQuery(this.query.substring(0, this.caret) + this.query.substring(this.caret + 1), this.caret);
            }
            break;
         case 262:
            this.selectAll = false;
            this.caret = Math.min(this.query.length(), this.caret + 1);
            break;
         case 263:
            this.selectAll = false;
            this.caret = Math.max(0, this.caret - 1);
            break;
         case 268:
            this.selectAll = false;
            this.caret = 0;
            break;
         case 269:
            this.selectAll = false;
            this.caret = this.query.length();
            break;
         default:
            return false;
      }

      this.resetBlink();
      return true;
   }

   private void setQuery(String q) {
      this.setQuery(q, q.length());
   }

   private void setQuery(String q, int caret) {
      this.query = q;
      this.caret = caret;
      this.selectAll = false;
      this.queryChanged.accept(q);
   }

   private void resetBlink() {
      this.focusSince = Anim.now();
      this.invalidate();
   }

   /** Three panels: what's drawn on names, which lists to use, and everything else. */
   private void drawSettings(Canvas c, float x, float y, float w, float h) {
      this.card(c, x, y, w, 30.0F, 11.0F);
      float px = x + 14.0F;
      float cy = y + 15.0F;
      px += c.text("Your nametag", Fonts.Weight.MEDIUM, 10.5F, px, cy, -7563866) + 12.0F;

      for (TiersView.Seg seg : this.preview) {
         if (seg.icon() != null) {
            c.image(seg.icon(), px, cy - 6.5F, 13.0F, 13.0F, 1.0F);
            px += 15.0F;
         } else {
            px += c.text(seg.text(), Fonts.Weight.SEMIBOLD, 12.0F, px, cy, seg.color());
         }
      }

      List<TiersView.Setting> names = new ArrayList<>();
      List<TiersView.Setting> lists = new ArrayList<>();
      List<TiersView.Setting> other = new ArrayList<>();

      for (TiersView.Setting s : this.settings) {
         if (s.id().startsWith("list_") || s.id().equals("retired")) {
            lists.add(s);
         } else if (s.id().equals("duelcard") || s.id().equals("refresh")) {
            other.add(s);
         } else {
            names.add(s);
         }
      }

      float gap = 8.0F;
      float colW = (w - gap * 2.0F) / 3.0F;
      float top = y + 38.0F;
      this.drawGroup(c, "NAMETAGS & TAB LIST", names, x, top, colW, h - 38.0F);
      this.drawGroup(c, "TIER LISTS", lists, x + colW + gap, top, colW, h - 38.0F);
      this.drawGroup(c, "DUELS & DATA", other, x + (colW + gap) * 2.0F, top, colW, h - 38.0F);
   }

   private void drawGroup(Canvas c, String title, List<TiersView.Setting> group, float x, float y, float w, float h) {
      this.card(c, x, y, w, h, 12.0F);
      c.text(title, Fonts.Weight.SEMIBOLD, 9.0F, x + 14.0F, y + 13.0F, -7563866);
      float rowH = Math.min(23.0F, (h - 28.0F) / Math.max(1, group.size()));

      for (int i = 0; i < group.size(); i++) {
         this.drawSetting(c, group.get(i), x + 5.0F, y + 23.0F + i * rowH, w - 10.0F, rowH);
      }
   }

   private void drawSetting(Canvas c, TiersView.Setting s, float x, float y, float w, float h) {
      String id = "set:" + s.id();
      Supplier<TiersView.Tip> tip = s.tip() == null ? null : () -> new TiersView.Tip(List.of(new TiersView.Line(s.tip(), -1, false)));
      this.hit(x, y, w, h, id, s.act(), tip);
      float hv = this.sm("h:" + id, this.hoverId.equals(id) ? 1.0F : 0.0F, 50.0F);
      if (hv > 0.01F) {
         c.fillRRect(x, y, w, h, 7.0F, Anim.fade(-1, 0.09F * hv));
      }

      float cy = y + h / 2.0F;
      float right = x + w - 9.0F;
      if (s.kind() == TiersView.Kind.BUTTON) {
         c.text(s.label(), Fonts.Weight.SEMIBOLD, 11.0F, x + 9.0F, cy, -7639809);
      } else if (s.kind() == TiersView.Kind.TOGGLE) {
         float t = this.sm("on:" + s.id(), s.on().getAsBoolean() ? 1.0F : 0.0F, 55.0F);
         c.text(c.fit(s.label(), Fonts.Weight.MEDIUM, 11.0F, w - 50.0F), Fonts.Weight.MEDIUM, 11.0F, x + 9.0F, cy, -1);
         float tw = 24.0F;
         float th = 13.0F;
         float tx = right - tw;
         c.fillRRect(tx, cy - th / 2.0F, tw, th, th / 2.0F, Anim.mix(0x45FFFFFF, Anim.fade(-10755203, 0.9F), t));
         c.fillCircle(tx + th / 2.0F + t * (tw - th), cy, th / 2.0F - 1.7F, -1);
      } else {
         String value = s.value().get();
         float vw = c.text(value, Fonts.Weight.SEMIBOLD, 11.0F, right, cy, -7639809, 2);
         c.text(c.fit(s.label(), Fonts.Weight.MEDIUM, 11.0F, w - 26.0F - vw), Fonts.Weight.MEDIUM, 11.0F, x + 9.0F, cy, -1);
      }
   }

   /** Wraps around at both ends. */
   private void turnPage(int by) {
      if (this.pages > 1) {
         this.page = Math.floorMod(this.page + by, this.pages);
         this.invalidate();
      }
   }

   public void scroll(double amount) {
      if ((this.tab == TiersView.Tab.PROFILE || this.tab == TiersView.Tab.LOOKUP) && amount != 0.0) {
         this.turnPage(amount < 0.0 ? 1 : -1);
      }
   }

   private void hit(float x, float y, float w, float h, String id, Runnable click, Supplier<TiersView.Tip> tip) {
      this.hits.add(new TiersView.Hit(x + this.ox, y + this.oy, w, h, id, click, tip));
   }

   public void hover(float mx, float my) {
      String id = "";

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         TiersView.Hit hit = this.hits.get(i);
         if ((hit.click() != null || hit.tip() != null) && hit.contains(mx, my)) {
            id = hit.id();
            break;
         }
      }

      if (!id.equals(this.hoverId)) {
         this.hoverId = id;
         this.invalidate();
      }

      this.mouseX = mx;
      this.mouseY = my;
   }

   public boolean click(float mx, float my) {
      TiersView.Hit target = null;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         TiersView.Hit hit = this.hits.get(i);
         if (hit.contains(mx, my) && hit.click() != null) {
            target = hit;
            break;
         }
      }

      boolean wasFocused = this.focus;
      if (target == null || !target.id().equals("field")) {
         this.focus = false;
      }

      if (wasFocused != this.focus) {
         this.invalidate();
      }

      if (target == null) {
         return false;
      }

      target.click().run();
      this.invalidate();
      return true;
   }

   public TiersView.Tip tipAt(float mx, float my) {
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         TiersView.Hit hit = this.hits.get(i);
         if (hit.tip() != null && hit.contains(mx, my)) {
            return hit.tip().get();
         }
      }

      return null;
   }

   public static float[] drawTip(Canvas c, TiersView.Tip tip) {
      List<TiersView.Line> lines = new ArrayList<>();

      for (TiersView.Line l : tip.lines()) {
         for (String s : wrap(c, l.text(), l.bold() ? Fonts.Weight.SEMIBOLD : Fonts.Weight.MEDIUM, 11.0F, 230.0F)) {
            lines.add(new TiersView.Line(s, l.color(), l.bold()));
         }
      }

      float tw = 0.0F;

      for (TiersView.Line l : lines) {
         tw = Math.max(tw, c.textWidth(l.text(), l.bold() ? Fonts.Weight.SEMIBOLD : Fonts.Weight.MEDIUM, 11.0F));
      }

      float lh = 15.0F;
      float pad = 9.0F;
      float m = 8.0F;
      float bw = tw + pad * 2.0F;
      float bh = lines.size() * lh + pad * 2.0F - 3.0F;
      c.shadow(m, m, bw, bh, 8.0F, 8.0F, Integer.MIN_VALUE, 2.0F);
      c.fillRRect(m, m, bw, bh, 8.0F, -233235161, -233893352);

      for (int i = 0; i < lines.size(); i++) {
         TiersView.Line l = lines.get(i);
         c.text(l.text(), l.bold() ? Fonts.Weight.SEMIBOLD : Fonts.Weight.MEDIUM, 11.0F, m + pad, m + pad + 4.0F + i * lh, l.color());
      }

      return new float[]{bw + m * 2.0F, bh + m * 2.0F};
   }

   private float sm(String key, float target, float halfLifeMs) {
      Anim.Smooth s = this.smooth.get(key);
      if (s == null) {
         s = new Anim.Smooth(target, halfLifeMs);
         this.smooth.put(key, s);
      }

      s.set(target);
      float v = s.get();
      if (Math.abs(v - target) > 0.001F) {
         this.animating = true;
      }

      return v;
   }

   public record Column(TierList list, TiersView.State state, TierProfile profile, boolean enabled, boolean showRetired) {
   }

   private record Hit(float x, float y, float w, float h, String id, Runnable click, Supplier<TiersView.Tip> tip) {
      boolean contains(float px, float py) {
         return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
      }
   }

   public enum Kind {
      TOGGLE,
      CYCLE,
      BUTTON;
   }

   public record Line(String text, int color, boolean bold) {
   }

   public record Seg(String text, int color, Img icon) {
   }

   public record Setting(String id, String label, TiersView.Kind kind, BooleanSupplier on, Supplier<String> value, Runnable act, String tip) {
   }

   public enum State {
      LOADING,
      FOUND,
      NOT_FOUND,
      ERROR;
   }

   public enum Tab {
      PROFILE("My Tiers"),
      LOOKUP("Lookup"),
      SETTINGS("Settings"),
      PLANNER("Planner");

      public final String title;

      Tab(String title) {
         this.title = title;
      }
   }

   public record Tip(List<TiersView.Line> lines) {
   }
}
