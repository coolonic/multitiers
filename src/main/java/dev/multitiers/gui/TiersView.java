package dev.multitiers.gui;

import dev.multitiers.render.Anim;
import dev.multitiers.render.Canvas;
import dev.multitiers.render.Fonts;
import dev.multitiers.render.Icons;
import dev.multitiers.render.Img;
import dev.multitiers.tier.Labels;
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
   /** Outer padding of the glass panel. */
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
   public String message = "";
   public int messageColor = -7563866;
   public String playerName = "";
   public String query = "";
   public int caret;
   public boolean focus;
   public boolean searching;
   /** True when the real glass renderer is active (otherwise the chrome falls back to a plain translucent panel). */
   public boolean glass;
   public List<TiersView.Setting> settings = List.of();
   public List<TiersView.Seg> preview = List.of();
   public Consumer<TiersView.Tab> tabSelected = t -> {};
   public Consumer<String> queryChanged = q -> {};
   public Runnable searchRequested = () -> {};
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
   private int blinkPhase = -1;
   private long focusSince;
   private boolean selectAll;
   private float scrollTarget;
   private float maxScroll;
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

   /** Ask for the back layer (model card, halo) to be redrawn. */
   public void markBack() {
      this.backDirty = true;
   }

   public boolean needsBack() {
      return this.backDirty;
   }

   public void setTab(TiersView.Tab t) {
      if (t != this.tab) {
         this.slideDir = t.ordinal() > this.tab.ordinal() ? 1 : -1;
         if (this.tab != TiersView.Tab.SETTINGS) {
            this.prevMain = this.tab;
         }

         this.tab = t;
         this.tabChangedAt = Anim.now();
         this.animUntil = this.tabChangedAt + 800L;
         this.scrollTarget = 0.0F;
         this.invalidate();
         this.markBack();
      }
   }

   public boolean needsRedraw() {
      if (this.dirty || this.animating || Anim.now() < this.animUntil) {
         return true;
      } else {
         return this.focus ? this.phase() != this.blinkPhase : false;
      }
   }

   private int phase() {
      return (int)((Anim.now() - this.focusSince) / 530L & 1L);
   }

   // ---- geometry (design units) ----

   public float cardX() {
      return this.x0 + this.w - M - MODEL_W;
   }

   public float cardY() {
      return this.contentY();
   }

   public float cardW() {
      return MODEL_W;
   }

   public float cardH() {
      return this.contentH();
   }

   private float contentY() {
      return this.y0 + M + TOP_H + GAP;
   }

   private float contentH() {
      return this.y0 + this.h - M - this.contentY();
   }

   private float leftX() {
      return this.x0 + M;
   }

   private float leftW() {
      return this.cardX() - GAP - this.leftX();
   }

   // ---- chrome layers ----

   /** Under the glass: the soft drop shadow (plus a plain fallback fill if the glass shader is unavailable). */
   public void drawChrome(Canvas c) {
      float x = this.x0;
      float y = this.y0;
      c.shadow(x, y, this.w, this.h, 18.0F, 26.0F, -1744830464, 8.0F);
      if (!this.glass) {
         c.fillRRect(x, y, this.w, this.h, 18.0F, -1609690856, -955445226);
         c.fillRRect(x, y, this.w, this.h * 0.55F, 18.0F, 654311423, 16777215);
         c.strokeRRect(x, y, this.w, this.h, 18.0F, 1.0F, 1728053247, 486539263);
      }
   }

   /** Over the glass but under the 3D model: the model card, halo and the player's name. */
   public void drawBack(Canvas c) {
      this.backDirty = false;
      if (this.tab != TiersView.Tab.SETTINGS) {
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

            for (int i = 3; i >= 1; i--) {
               float rx = this.modelW * (0.3F + 0.07F * i);
               float ry = 2.2F + 1.3F * i;
               c.fillRRect(mcx - rx, this.modelY + this.modelH - 3.0F - ry, rx * 2.0F, ry * 2.0F, ry, 637534208);
            }
         }

         float cx = x + w / 2.0F;
         if (!this.playerName.isEmpty()) {
            String n = c.fit(this.playerName, Fonts.Weight.BOLD, 14.0F, w - 24.0F);
            c.text(n, Fonts.Weight.BOLD, 14.0F, cx, y + h - 38.0F, -1, 1);
            String best = this.bestLine();
            if (best != null) {
               c.text(c.fit(best, Fonts.Weight.MEDIUM, 10.5F, w - 20.0F), Fonts.Weight.MEDIUM, 10.5F, cx, y + h - 20.0F, -7563866, 1);
            }
         } else {
            c.text("No player", Fonts.Weight.MEDIUM, 11.5F, cx, y + h / 2.0F, -7563866, 1);
         }
      }
   }

   private String bestLine() {
      if (this.columns == null) {
         return null;
      } else {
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

         return best == null ? null : "Best: " + best.label() + " " + Labels.shortTitle(bestList.mode(best.mode()));
      }
   }

   /** A frosted sub-card that sits on top of the glass panel. */
   private void card(Canvas c, float x, float y, float w, float h, float r) {
      c.fillRRect(x, y, w, h, r, Anim.fade(-1, 0.115F), Anim.fade(-1, 0.05F));
      c.fillRRect(x + 1.0F, y + 1.0F, w - 2.0F, Math.min(34.0F, h * 0.4F), r - 1.0F, Anim.fade(-1, 0.07F), Anim.fade(-1, 0.0F));
      c.strokeRRect(x, y, w, h, r, 1.0F, Anim.fade(-1, 0.3F), Anim.fade(-1, 0.09F));
   }

   // ---- main draw ----

   public void drawUi(Canvas c, float mx, float my) {
      this.animating = false;
      this.hits.clear();
      this.ox = 0.0F;
      this.oy = 0.0F;
      this.mouseX = mx;
      this.mouseY = my;
      this.blinkPhase = this.phase();
      this.drawTopBar(c);
      float slide = Anim.OUT_EXPO.apply(Anim.clamp01((float)(Anim.now() - this.tabChangedAt) / 380.0F));
      float slideX = (1.0F - slide) * 20.0F * this.slideDir;
      float cx = this.leftX();
      float cy = this.contentY();
      float ch = this.contentH();
      c.save();
      c.clip(cx - 2.0F, cy - 6.0F, this.w - 2.0F * M + 4.0F, ch + 12.0F);
      c.translate(slideX, 0.0F);
      this.ox = slideX;
      if (this.tab == TiersView.Tab.SETTINGS) {
         this.drawSettings(c, cx, cy, this.w - 2.0F * M, ch);
      } else {
         this.drawResults(c, cx, cy, this.leftW(), ch);
      }

      c.restore();
      this.ox = 0.0F;
      this.oy = 0.0F;
      this.dirty = false;
   }

   private void drawTopBar(Canvas c) {
      float y = this.y0 + M;
      float right = this.x0 + this.w - M;
      float sw = 82.0F;
      float bx = right - sw;
      boolean inSettings = this.tab == TiersView.Tab.SETTINGS;
      this.button(c, "settings", "Settings", bx, y, sw, TOP_H, inSettings, true, () -> this.tabSelected.accept(inSettings ? this.prevMain : TiersView.Tab.SETTINGS));
      right = bx - 8.0F;
      if (this.tab != TiersView.Tab.PROFILE) {
         float yw = 96.0F;
         bx = right - yw;
         this.button(c, "home", "Your Tiers", bx, y, yw, TOP_H, false, true, () -> this.tabSelected.accept(TiersView.Tab.PROFILE));
         right = bx - 8.0F;
      }

      float bw = 74.0F;
      bx = right - bw;
      this.button(c, "search", "Search", bx, y, bw, TOP_H, false, !this.searching, this.searchRequested);
      right = bx - 8.0F;
      this.drawField(c, this.x0 + M, y, right - (this.x0 + M), TOP_H);
   }

   /** Glass pill button. */
   private void button(Canvas c, String id, String label, float x, float y, float w, float h, boolean active, boolean enabled, Runnable click) {
      if (enabled) {
         this.hit(x, y, w, h, id, click, null);
      }

      float hv = this.sm("h:" + id, enabled && this.hoverId.equals(id) ? 1.0F : 0.0F, 50.0F);
      float on = this.sm("on:" + id, active ? 1.0F : 0.0F, 60.0F);
      float r = h / 2.0F;
      int accent = ACCENT;
      c.fillRRect(
         x,
         y,
         w,
         h,
         r,
         Anim.mix(Anim.fade(-1, 0.1F + 0.07F * hv), Anim.fade(accent, 0.45F), on),
         Anim.mix(Anim.fade(-1, 0.045F + 0.05F * hv), Anim.fade(accent, 0.26F), on)
      );
      c.strokeRRect(x, y, w, h, r, 1.0F, Anim.mix(Anim.fade(-1, 0.3F + 0.2F * hv), Anim.fade(accent, 0.95F), on), Anim.mix(Anim.fade(-1, 0.1F), Anim.fade(accent, 0.5F), on));
      c.text(label, Fonts.Weight.SEMIBOLD, 11.5F, x + w / 2.0F, y + h / 2.0F, enabled ? -1 : -7563866, 1);
   }

   private void drawField(Canvas c, float x, float y, float w, float h) {
      float focusV = this.sm("focus", this.focus ? 1.0F : 0.0F, 70.0F);
      float r = h / 2.0F;
      c.fillRRect(x, y, w, h, r, Anim.mix(Anim.fade(-1, 0.07F), Anim.fade(0xFF000000, 0.34F), focusV), Anim.mix(Anim.fade(-1, 0.035F), Anim.fade(0xFF000000, 0.26F), focusV));
      c.strokeRRect(x, y, w, h, r, 1.0F, Anim.mix(Anim.fade(-1, 0.3F), Anim.fade(ACCENT, 0.95F), focusV), Anim.mix(Anim.fade(-1, 0.1F), Anim.fade(ACCENT, 0.5F), focusV));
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
            c.fillRRect(tx - 2.0F, cy - 8.0F, sw + 4.0F, 16.0F, 4.0F, Anim.fade(ACCENT, 0.4F));
         }

         c.text(this.query, Fonts.Weight.MEDIUM, 11.5F, tx, cy, -1);
      }

      if (this.focus && this.phase() == 0) {
         int cp = Math.min(this.caret, this.query.length());
         float cx = tx + c.textWidth(this.query.substring(0, cp), Fonts.Weight.MEDIUM, 11.5F);
         c.fillRRect(cx, cy - 8.0F, 1.3F, 16.0F, 0.6F, -1);
      }
   }

   // ---- results ----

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
         float colH = h - INFO_H - GAP;
         this.drawColumns(c, tiered, x, y, w, colH);
         this.drawInfo(c, x, y + colH + GAP, w, INFO_H);
      }
   }

   private static boolean isTiered(TiersView.Column col) {
      return col.profile() != null && !col.profile().rankings().isEmpty();
   }

   private void drawColumns(Canvas c, List<TiersView.Column> cols, float x, float y, float w, float h) {
      int n = cols.size();
      float gap = 8.0F;
      float cw = Math.min(MAX_COL_W, (w - gap * (n - 1)) / n);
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
      c.fillRRect(x + 1.0F, y + 1.0F, w - 2.0F, 46.0F, 11.0F, Anim.fade(accent, 0.22F), Anim.fade(accent, 0.0F));
      c.fillRRect(x + 12.0F, y + 1.5F, w - 24.0F, 2.2F, 1.1F, Anim.fade(accent, 1.0F));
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

      float ry = y + 38.0F;
      String rank = PointsX.rank(profile.overall());
      float rankW = c.text(c.fit(rank, Fonts.Weight.BOLD, 11.5F, w - 18.0F), Fonts.Weight.BOLD, 11.5F, x + 10.0F, ry, -10133);
      String region = profile.region();
      if (region != null && !region.isEmpty()) {
         float regionW = c.textWidth(region, Fonts.Weight.BOLD, 10.5F);
         if (10.0F + rankW + 6.0F + regionW <= w - 10.0F) {
            c.text(region, Fonts.Weight.BOLD, 10.5F, x + w - 10.0F, ry, profile.regionColor(), 2);
         }
      }

      float py = y + 54.0F;
      String pts = c.fit(PointsX.fmt(profile), Fonts.Weight.SEMIBOLD, 11.0F, w - 20.0F);
      float ptsW = c.text(pts, Fonts.Weight.SEMIBOLD, 11.0F, x + 10.0F, py, profile.titleColor());
      this.hit(
         x + 8.0F,
         py - 8.0F,
         ptsW + 4.0F,
         16.0F,
         "pts:" + index,
         null,
         () -> new TiersView.Tip(List.of(new TiersView.Line(profile.title(), profile.titleColor(), true)))
      );
      c.fillRRect(x + 11.0F, y + 66.0F, w - 22.0F, 1.0F, 0.0F, 587202559);
      List<Ranking> rankings = profile.rankings();
      float rowsTop = y + 74.0F;
      float rowH = Math.max(13.0F, Math.min(19.0F, (y + h - 8.0F - rowsTop) / rankings.size()));
      float icon = Math.min(rowH - 3.0F, 15.0F);

      for (int i = 0; i < rankings.size(); i++) {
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
         c.text(label, Fonts.Weight.SEMIBOLD, 11.0F, x + w - 10.0F, mid, dim ? -10854288 : r.color(), 2);
         Img img = Icons.mode(list, r.mode());
         float tx = x + 10.0F;
         if (img != null) {
            c.image(img, tx, mid - icon / 2.0F, icon, icon, dim ? 0.45F : 1.0F);
            tx += icon + 5.0F;
         }

         float room = x + w - 10.0F - labelW - 5.0F - tx;
         String title = Labels.shortTitle(mode);
         String name = null;
         if (c.textWidth(title, Fonts.Weight.MEDIUM, 11.0F) <= room) {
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

   private static String abbr(String title) {
      return Labels.abbr(title);
   }

   // ---- tier predictor ----

   private void drawInfo(Canvas c, float x, float y, float w, float h) {
      this.card(c, x, y, w, h, 12.0F);
      c.text("TIER PREDICTOR", Fonts.Weight.SEMIBOLD, 9.0F, x + 12.0F, y + 12.0F, Anim.fade(-7563866, 0.95F));
      c.text("estimates, not official", Fonts.Weight.MEDIUM, 9.0F, x + w - 12.0F, y + 12.0F, Anim.fade(-7563866, 0.8F), 2);
      if (this.estimates.isEmpty()) {
         this.drawWrapped(c, "Nothing to estimate. Your rankings are recent, or there is no related kit to compare against.", x + w / 2.0F, y + h / 2.0F + 6.0F, w - 60.0F, -7563866);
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

   private void drawEstimate(Canvas c, int index, Predictor.Estimate e, float x, float y, float w, float h) {
      String id = "est:" + index;
      this.hit(x, y, w, h, id, null, () -> this.estimateTip(e));
      float hv = this.sm("h:" + id, this.hoverId.equals(id) ? 1.0F : 0.0F, 50.0F);
      c.fillRRect(x, y, w, h, 9.0F, Anim.fade(-1, 0.07F + 0.06F * hv), Anim.fade(-1, 0.035F + 0.04F * hv));
      c.strokeRRect(x, y, w, h, 9.0F, 1.0F, Anim.fade(-1, 0.18F + 0.1F * hv), Anim.fade(-1, 0.06F));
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
      c.text(c.fit(Labels.shortTitle(e.mode()), Fonts.Weight.SEMIBOLD, 11.0F, x + w - 9.0F - ageW - 6.0F - tx), Fonts.Weight.SEMIBOLD, 11.0F, tx, r1, -1);
      float px = x + 10.0F;
      px += c.text(e.base().label(), Fonts.Weight.SEMIBOLD, 12.0F, px, r2, Anim.fade(e.base().color(), 0.7F)) + 6.0F;
      px += c.text(">", Fonts.Weight.BOLD, 11.0F, px, r2, -7563866) + 6.0F;
      String est = "~" + e.label();
      float ew = c.textWidth(est, Fonts.Weight.BOLD, 12.0F) + 14.0F;
      c.fillRRect(px, r2 - 9.0F, ew, 18.0F, 6.0F, Anim.fade(e.color(), 0.2F));
      c.strokeRRect(px, r2 - 9.0F, ew, 18.0F, 6.0F, 1.0F, Anim.fade(e.color(), 0.85F));
      c.text(est, Fonts.Weight.BOLD, 12.0F, px + ew / 2.0F, r2, e.color(), 1);

      for (int i = 0; i < 3; i++) {
         c.fillCircle(x + w - 12.0F - (2 - i) * 7.0F, r2, 2.1F, i < e.confidence() ? Anim.fade(GOLD, 0.95F) : Anim.fade(-1, 0.2F));
      }
   }

   private TiersView.Tip estimateTip(Predictor.Estimate e) {
      List<TiersView.Line> lines = new ArrayList<>();
      lines.add(new TiersView.Line(e.list().displayName + " " + e.mode().title(), e.list().accent, true));
      lines.add(new TiersView.Line("Tested " + e.months() + " months ago: " + e.base().label(), e.base().color(), false));
      lines.add(new TiersView.Line("Estimated now: ~" + e.label(), e.color(), true));
      TierList.Mode am = e.anchorList().mode(e.anchor().mode());
      lines.add(new TiersView.Line("Because " + am.title() + " " + e.anchor().label() + " (" + e.anchorList().displayName + ") was tested more recently.", -1, false));
      String conf = e.confidence() >= 3 ? "high" : (e.confidence() == 2 ? "medium" : "low");
      lines.add(new TiersView.Line("Confidence: " + conf, -7563866, false));
      lines.add(new TiersView.Line("A guess from test age and related kits. It never changes your real tier.", -7563866, false));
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
      lines.add(new TiersView.Line(list.displayName + " " + mode.title(), list.accent, true));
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

   // ---- input ----

   public boolean charTyped(char ch) {
      if (!this.focus) {
         return false;
      } else if (ch < 128 && (Character.isLetterOrDigit(ch) || ch == '_')) {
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
      } else {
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

   // ---- settings ----

   private void drawSettings(Canvas c, float x, float y, float w, float h) {
      float rowH = 28.0F;
      float gapY = 6.0F;
      float gapX = 7.0F;
      float colW = (w - gapX) / 2.0F;
      int rows = (this.settings.size() + 1) / 2;
      float virtual = 60.0F + rows * (rowH + gapY);
      this.maxScroll = Math.max(0.0F, virtual - h);
      this.scrollTarget = Math.max(0.0F, Math.min(this.scrollTarget, this.maxScroll));
      float scroll = this.sm("scroll", this.scrollTarget, 60.0F);
      c.translate(0.0F, -scroll);
      this.oy = -scroll;
      this.card(c, x, y, w, 34.0F, 11.0F);
      float px = x + 14.0F;
      float cy = y + 17.0F;
      px += c.text("Preview", Fonts.Weight.MEDIUM, 10.5F, px, cy, -7563866) + 12.0F;

      for (TiersView.Seg seg : this.preview) {
         if (seg.icon() != null) {
            c.image(seg.icon(), px, cy - 6.5F, 13.0F, 13.0F, 1.0F);
            px += 15.0F;
         } else {
            px += c.text(seg.text(), Fonts.Weight.SEMIBOLD, 12.0F, px, cy, seg.color());
         }
      }

      float ty = y + 44.0F;
      c.text("NAMETAG SETTINGS", Fonts.Weight.SEMIBOLD, 9.0F, x + 3.0F, ty + 4.0F, Anim.fade(-7563866, 0.9F));
      float gy = ty + 16.0F;

      for (int i = 0; i < this.settings.size(); i++) {
         TiersView.Setting s = this.settings.get(i);
         float sx = x + i % 2 * (colW + gapX);
         float sy = gy + i / 2 * (rowH + gapY);
         this.drawSetting(c, s, sx, sy, colW, rowH);
      }

      this.oy = 0.0F;
   }

   private void drawSetting(Canvas c, TiersView.Setting s, float x, float y, float w, float h) {
      String id = "set:" + s.id();
      Supplier<TiersView.Tip> tip = s.tip() == null ? null : () -> new TiersView.Tip(List.of(new TiersView.Line(s.tip(), -1, false)));
      this.hit(x, y, w, h, id, s.act(), tip);
      float hv = this.sm("h:" + id, this.hoverId.equals(id) ? 1.0F : 0.0F, 50.0F);
      if (s.kind() == TiersView.Kind.BUTTON) {
         c.fillRRect(
            x,
            y,
            w,
            h,
            10.0F,
            Anim.mix(Anim.fade(-7639809, 0.22F), Anim.fade(-7639809, 0.5F), hv),
            Anim.mix(Anim.fade(-7639809, 0.12F), Anim.fade(-7639809, 0.32F), hv)
         );
         c.strokeRRect(x, y, w, h, 10.0F, 1.0F, Anim.fade(-7639809, 0.55F + 0.4F * hv), Anim.fade(-7639809, 0.3F));
         c.text(s.label(), Fonts.Weight.SEMIBOLD, 11.5F, x + w / 2.0F, y + h / 2.0F, -1, 1);
      } else {
         c.fillRRect(x, y, w, h, 10.0F, Anim.fade(-1, 0.09F + 0.06F * hv), Anim.fade(-1, 0.04F + 0.04F * hv));
         c.strokeRRect(x, y, w, h, 10.0F, 1.0F, Anim.fade(-1, 0.22F + 0.1F * hv), Anim.fade(-1, 0.07F));
         float cy = y + h / 2.0F;
         if (s.kind() == TiersView.Kind.TOGGLE) {
            boolean on = s.on().getAsBoolean();
            float t = this.sm("on:" + s.id(), on ? 1.0F : 0.0F, 55.0F);
            c.text(c.fit(s.label(), Fonts.Weight.MEDIUM, 11.5F, w - 58.0F), Fonts.Weight.MEDIUM, 11.5F, x + 12.0F, cy, -1);
            float tw = 28.0F;
            float th = 15.0F;
            float tx = x + w - 12.0F - tw;
            float tyy = cy - th / 2.0F;
            c.fillRRect(tx, tyy, tw, th, th / 2.0F, Anim.mix(1157627903, Anim.fade(-10755203, 0.9F), t));
            c.strokeRRect(tx, tyy, tw, th, th / 2.0F, 1.0F, Anim.mix(822083583, Anim.fade(-10755203, 0.55F), t));
            float kx = tx + 2.0F + t * (tw - th);
            c.fillCircle(kx + (th - 4.0F) / 2.0F, cy, (th - 4.0F) / 2.0F + 0.3F, -1);
         } else {
            String value = s.value().get();
            float vw = c.text(value, Fonts.Weight.SEMIBOLD, 11.5F, x + w - 12.0F, cy, -7639809, 2);
            c.text(c.fit(s.label(), Fonts.Weight.MEDIUM, 11.5F, w - 30.0F - vw), Fonts.Weight.MEDIUM, 11.5F, x + 12.0F, cy, -1);
         }
      }
   }

   public void scroll(double amount) {
      if (this.tab == TiersView.Tab.SETTINGS) {
         this.scrollTarget = (float)Math.max(0.0, Math.min(this.scrollTarget - amount * 28.0, (double)this.maxScroll));
         this.invalidate();
      }
   }

   // ---- hit testing / tooltips ----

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
      } else {
         target.click().run();
         this.invalidate();
         return true;
      }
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
      c.strokeRRect(m, m, bw, bh, 8.0F, 1.0F, 1157627903, 486539263);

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

   public static enum Kind {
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

   public static enum State {
      LOADING,
      FOUND,
      NOT_FOUND,
      ERROR;
   }

   public static enum Tab {
      PROFILE("My Tiers"),
      LOOKUP("Lookup"),
      SETTINGS("Settings");

      public final String title;

      private Tab(String title) {
         this.title = title;
      }
   }

   public record Tip(List<TiersView.Line> lines) {
   }
}
