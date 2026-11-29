package dev.multitiers.gui;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import dev.multitiers.MultiTiers;
import dev.multitiers.config.Config;
import dev.multitiers.render.Anim;
import dev.multitiers.render.Icons;
import dev.multitiers.render.SkinModel3D;
import dev.multitiers.tier.Planner;
import dev.multitiers.tier.PointsX;
import dev.multitiers.tier.Predictor;
import dev.multitiers.tier.Ranking;
import dev.multitiers.tier.TierCache;
import dev.multitiers.tier.TierList;
import dev.multitiers.tier.TierText;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.player.PlayerSkin;

public class TiersScreen extends Screen {
   private static final int SHADOW_MARGIN = 26;
   private static String lookupQuery = "";
   private static GameProfile lookupProfile;
   private static Supplier<PlayerSkin> lookupSkin;
   private static String lookupError;
   private static boolean searching;
   private TiersScreen.Tab tab;
   private boolean autoSearch;
   private final TiersView view = new TiersView();
   private final Anim.Tween open = new Anim.Tween(0.0F).to(1.0F, 420L, Anim.OUT_CUBIC);
   private Layer chrome;
   private Layer back;
   private float k = 1.0F;
   private Layer ui;
   private Layer tip;
   private boolean chromeDirty = true;
   private static final long REDRAW_MS = 15L;
   private long lastRedraw;
   private final Anim.Smooth lightX = new Anim.Smooth(0.2F, 60.0F);
   private final Anim.Smooth lightY = new Anim.Smooth(0.0F, 60.0F);
   private String tipKey = "";
   private float[] tipSize = new float[]{0.0F, 0.0F};
   private int dataKey = Integer.MIN_VALUE;
   private static final float FILL = 0.86F;
   private int w;
   private int h;
   private float u = 1.0F;
   private float gx;
   private float gy;

   public TiersScreen(TiersScreen.Tab tab, String lookup) {
      super(Component.literal("MultiTiers"));
      this.tab = tab;
      if (lookup != null && !lookup.isBlank()) {
         lookupQuery = lookup;
         this.autoSearch = true;
      }

      this.view.tab = viewTab(tab);
      this.view.focus = tab == TiersScreen.Tab.LOOKUP;
      this.view.query = lookupQuery;
      this.view.caret = lookupQuery.length();
      this.view.queryChanged = q -> lookupQuery = q;
      this.view.searchRequested = this::search;
      this.view.shareRequested = this::share;
      this.view.tabSelected = t -> this.switchTab(TiersScreen.Tab.values()[t.ordinal()]);
      this.view.settings = this.buildSettings();
      TierCache.expireOlderThan(Minecraft.getInstance().getGameProfile().id(), 180000L);
   }

   private static TiersView.Tab viewTab(TiersScreen.Tab tab) {
      return TiersView.Tab.values()[tab.ordinal()];
   }

   protected void init() {
      this.closeLayers();
      Window window = this.minecraft.getWindow();
      int guiScale = Crisp.gui(1, window.getGuiScale());
      float k = Crisp.min(window.getWidth() * 0.86F / 880.0F, window.getHeight() * 0.86F / 360.0F);
      this.u = k / guiScale;
      this.w = 880;
      this.h = 360;
      this.gx = Crisp.center(this.width, this.w * this.u);
      this.gy = Crisp.center(this.height, this.h * this.u);
      this.k = k;
      this.chrome = new Layer("chrome", -26, -26, this.w + 52, this.h + 52, k);
      this.back = new Layer("back", 0, 0, this.w, this.h, k);
      this.ui = new Layer("ui", 0, 0, this.w, this.h, k);
      this.tip = new Layer("tip", 0, 0, 270, 200, k);
      this.view.glass = Glass.ready();
      this.view.layout(0.0F, 0.0F, this.w, this.h);
      this.view.clipboard = () -> this.minecraft.keyboardHandler.getClipboard();
      this.view.playerName = this.tab == TiersScreen.Tab.LOOKUP ? (lookupProfile != null ? lookupProfile.name() : "") : this.ownProfile().name();
      // new layers start blank, so everything derived from the data has to be rebuilt
      this.dataKey = Integer.MIN_VALUE;
      this.view.searching = searching;
      Supplier<PlayerSkin> skin = this.tab == TiersScreen.Tab.LOOKUP ? lookupSkin : this.ownSkin();
      if (this.tab == TiersScreen.Tab.SETTINGS || this.tab == TiersScreen.Tab.PLANNER) {
         skin = null;
      }

      float sx = this.view.cardX();
      float sy = this.view.cardY();
      float sw = this.view.cardW();
      float sh = this.view.cardH();
      this.view.hasModel = skin != null;
      if (skin != null) {
         int modelH = (int)Math.min(sh - 74.0F, 220.0F);
         int modelW = (int)Math.min(sw - 28.0F, modelH * 2 / 3.0F);
         int mx = Math.round(sx + (sw - modelW) / 2.0F);
         int my = Math.round(sy + 10.0F + (sh - 74.0F - modelH) / 2.0F);
         SkinModel3D model = new SkinModel3D(Math.round(modelW * this.u), Math.round(modelH * this.u), Minecraft.getInstance().getEntityModels(), skin);
         model.pose = this.view::titleLevel;
         model.setPosition(Math.round(this.gx + mx * this.u), Math.round(this.gy + my * this.u));
         this.addRenderableWidget(model);
         this.view.modelX = mx;
         this.view.modelY = my;
         this.view.modelW = modelW;
         this.view.modelH = modelH;
      }

      this.chromeDirty = true;
      this.lastRedraw = 0L;
      this.view.invalidate();
      if (this.autoSearch) {
         this.autoSearch = false;
         this.search();
      }
   }

   private void closeLayers() {
      if (this.chrome != null) {
         this.chrome.close();
      }

      if (this.back != null) {
         this.back.close();
      }

      if (this.ui != null) {
         this.ui.close();
      }

      if (this.tip != null) {
         this.tip.close();
      }

      this.chrome = this.back = this.ui = this.tip = null;
      this.tipKey = "";
   }

   public void removed() {
      this.closeLayers();
      super.removed();
   }

   private void switchTab(TiersScreen.Tab tab) {
      if (this.tab != tab) {
         this.tab = tab;
         this.view.setTab(viewTab(tab));
         if (tab == TiersScreen.Tab.LOOKUP) {
            this.view.focus = true;
         }

         this.rebuildWidgets();
      }
   }

   private List<TiersView.Setting> buildSettings() {
      Config var1 = Config.get();
      ArrayList var2 = new ArrayList();
      var2.add(toggle("enabled", "Tiers enabled", () -> var1.enabled, v -> var1.enabled = v, null));
      var2.add(
         cycle(
            "mode",
            "Show",
            () -> var1.displayMode.title,
            () -> var1.displayMode = var1.displayMode.next(),
            "Every tier: all rankings from each list\nHighest tier: best ranking from each list\nMost recent tier: latest ranking from each list"
         )
      );

      for (TierList var6 : TierList.values()) {
         var2.add(toggle("list_" + var6.name(), var6.displayName, () -> var1.isEnabled(var6), v -> var1.setEnabled(var6, v), null));
      }

      var2.add(toggle("retired", "Retired tiers", () -> var1.showRetired, v -> var1.showRetired = v, "Include retired rankings (shown as R...)"));
      var2.add(toggle("nametags", "Nametags", () -> var1.nametags, v -> var1.nametags = v, null));
      var2.add(toggle("tablist", "Tab list", () -> var1.tabList, v -> var1.tabList = v, null));
      var2.add(toggle("icons", "Gamemode icons", () -> var1.showIcons, v -> var1.showIcons = v, null));
      var2.add(
         toggle(
            "logos",
            "Tier list logos",
            () -> var1.showListLogos,
            v -> var1.showListLogos = v,
            "Show the MCTiers / PvPTiers / SubTiers logo before each list's tiers"
         )
      );
      var2.add(cycle("position", "Position", () -> var1.prefix ? "Before name" : "After name", () -> var1.prefix = !var1.prefix, null));
      var2.add(
         toggle(
            "autodetect",
            "Auto kit detect",
            () -> var1.autoDetect,
            v -> var1.autoDetect = v,
            "Show the tier for the kit a player is using (from the gear they hold and wear).\nFalls back to the Show setting when the kit is unknown or unranked."
         )
      );
      var2.add(
         toggle(
            "duelcard",
            "Opponent card in duels",
            () -> var1.duelCard,
            v -> var1.duelCard = v,
            "When there's exactly one other armoured player nearby, show their skin and current-kit tiers.\nIt leaves on the first hit, or after 5 seconds."
         )
      );
      var2.add(PointsX.overrideSetting());
      var2.add(PointsX.sepSetting());
      var2.add(
         new TiersView.Setting(
            "refresh", "Refresh tiers", TiersView.Kind.BUTTON, null, null, TiersScreen::refreshAll, "Clear the cache and re-download everyone's tiers"
         )
      );
      return var2;
   }

   private static TiersView.Setting toggle(String id, String label, BooleanSupplier get, Consumer<Boolean> set, String tip) {
      return new TiersView.Setting(id, label, TiersView.Kind.TOGGLE, get, null, () -> {
         set.accept(!get.getAsBoolean());
         Config.save();
      }, tip);
   }

   private static TiersView.Setting cycle(String id, String label, Supplier<String> value, Runnable action, String tip) {
      return new TiersView.Setting(id, label, TiersView.Kind.CYCLE, null, value, () -> {
         action.run();
         Config.save();
      }, tip);
   }

   private List<TiersView.Seg> buildPreview() {
      GameProfile me = this.ownProfile();
      Component decorated = TierText.decorate(me.id(), me.name(), Component.literal(me.name()));
      List<TiersView.Seg> segs = new ArrayList<>();
      decorated.visit((style, text) -> {
         TextColor tc = style.getColor();
         int color = tc != null ? 0xFF000000 | tc.getValue() : -1;
         StringBuilder sb = new StringBuilder();

         for (char ch : text.toCharArray()) {
            if (ch >= '\ue000' && ch <= '\ue7ff') {
               if (!sb.isEmpty()) {
                  segs.add(new TiersView.Seg(sb.toString(), color, null));
               }

               sb.setLength(0);
               segs.add(new TiersView.Seg(null, 0, Icons.glyph(ch)));
            } else {
               sb.append(ch);
            }
         }

         if (!sb.isEmpty()) {
            segs.add(new TiersView.Seg(sb.toString(), color, null));
         }

         return Optional.empty();
      }, Style.EMPTY);
      return segs;
   }

   /** Text goes to the clipboard, the picture to the screenshots folder with a chat link to it. */
   private void share() {
      List<ShareArt.Entry> entries = ShareArt.entries(this.view.columns);
      String name = this.view.playerName;
      if (entries.isEmpty() || name.isEmpty()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      mc.keyboardHandler.setClipboard(ShareArt.text(name, entries));
      this.view.shared();
      Path file = mc.gameDirectory.toPath().resolve("screenshots").resolve("multitiers-" + name + "-" + System.currentTimeMillis() / 1000L + ".png");
      CompletableFuture.runAsync(() -> {
         try {
            Files.createDirectories(file.getParent());
            ImageIO.write(ShareArt.image(name, entries, 2.0F), "png", file.toFile());
         } catch (IOException e) {
            throw new UncheckedIOException(e);
         }
      }).whenComplete((done, err) -> mc.execute(() -> {
         if (err != null) {
            MultiTiers.LOGGER.warn("Could not save the share image", err);
            mc.gui.getChat().addMessage(Component.literal("Tiers copied as text, but the image couldn't be saved."));
         } else {
            mc.gui
               .getChat()
               .addMessage(
                  Component.literal("Tiers copied as text. Image saved: ")
                     .append(
                        Component.literal("[open folder]")
                           .withStyle(style -> style.withColor(0x8B9DFF).withUnderlined(true).withClickEvent(new ClickEvent.OpenFile(file.getParent())))
                     )
               );
         }
      }));
   }

   private void search() {
      String query = lookupQuery.trim();
      if (!query.matches("[A-Za-z0-9_]{1,16}")) {
         lookupError = "That isn't a valid username";
         this.view.invalidate();
         if (this.tab != TiersScreen.Tab.LOOKUP) {
            this.switchTab(TiersScreen.Tab.LOOKUP);
         }
      } else {
         searching = true;
         lookupError = null;
         if (this.tab != TiersScreen.Tab.LOOKUP) {
            this.switchTab(TiersScreen.Tab.LOOKUP);
         } else {
            this.rebuildIfOpen();
         }

         TierCache.lookup(query)
            .thenApplyAsync(found -> found.map(TiersScreen::withSkin), Util.backgroundExecutor())
            .whenComplete((profile, err) -> Minecraft.getInstance().execute(() -> {
            searching = false;
            if (err == null && profile != null && !profile.isEmpty()) {
               lookupProfile = profile.get();
               lookupSkin = Minecraft.getInstance().getSkinManager().createLookup(lookupProfile, false);
            } else {
               lookupError = "No Minecraft account named \"" + query + "\"";
            }

            this.rebuildIfOpen();
         }));
      }
   }

   /**
    * Name lookups only give an id and a name. Without the textures that come with the full profile, Minecraft can
    * only draw a default skin. Blocks on Mojang, so call it off the render thread.
    */
   private static GameProfile withSkin(GameProfile found) {
      try {
         ProfileResult full = Minecraft.getInstance().services().sessionService().fetchProfile(found.id(), true);
         if (full != null) {
            return full.profile();
         }
      } catch (RuntimeException e) {
         MultiTiers.LOGGER.warn("Could not fetch the skin for {}", found.name(), e);
      }

      return found;
   }

   private void rebuildIfOpen() {
      if (Minecraft.getInstance().screen == this && this.tab == TiersScreen.Tab.LOOKUP) {
         this.rebuildWidgets();
      }
   }

   private GameProfile ownProfile() {
      return Minecraft.getInstance().getGameProfile();
   }

   private Supplier<PlayerSkin> ownSkin() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null ? mc.player::getSkin : mc.getSkinManager().createLookup(this.ownProfile(), true);
   }

   private List<TiersView.Column> columnsFor(UUID uuid, Config config) {
      List<TiersView.Column> cols = new ArrayList<>();
      TierCache.requestPlacement(uuid);

      for (TierList list : TierList.values()) {
         TierCache.Entry e = TierCache.get(uuid, list);
         cols.add(new TiersView.Column(list, TiersView.State.valueOf(e.state().name()), e.profile(), config.isEnabled(list), config.showRetired));
      }

      return cols;
   }

   private void syncData() {
      Config config = Config.get();
      List<TiersView.Column> cols = null;
      String msg = "";
      int msgColor = -7563866;
      switch (this.tab) {
         case PROFILE:
         case PLANNER:
            UUID self = TierCache.resolve(this.ownProfile().id(), this.ownProfile().name());
            if (self == null) {
               msg = "Resolving your account...";
            } else {
               cols = this.columnsFor(self, config);
            }
            break;
         case LOOKUP:
            if (searching) {
               msg = "Searching...";
            } else if (lookupError != null) {
               msg = lookupError;
               msgColor = -41121;
            } else if (lookupProfile != null) {
               cols = this.columnsFor(lookupProfile.id(), config);
            } else {
               msg = "Look up anyone's MCTiers, PvPTiers and SubTiers ranks";
            }
         case SETTINGS:
      }

      int key = 17 * this.tab.ordinal() + msg.hashCode() + (searching ? 1 : 0);
      if (cols != null) {
         for (TiersView.Column col : cols) {
            key = key * 31 + col.state().ordinal() * 7 + System.identityHashCode(col.profile()) + (col.enabled() ? 1 : 0) + (col.showRetired() ? 3 : 0);
         }
      }

      this.view.columns = cols;
      this.view.message = msg;
      this.view.messageColor = msgColor;
      this.view.searching = searching;
      if (key != this.dataKey) {
         this.dataKey = key;
         this.view.estimates = this.predict(cols);
         this.view.plan = this.tab == TiersScreen.Tab.PLANNER ? plan(cols) : Map.of();
         this.view.playerName = this.tab == TiersScreen.Tab.LOOKUP ? (lookupProfile != null ? lookupProfile.name() : "") : this.ownProfile().name();
         this.view.invalidate();
         this.view.markBack();
      }
   }

   private static Map<TierList, List<Planner.Step>> plan(List<TiersView.Column> cols) {
      if (cols == null) {
         return Map.of();
      }

      // "not ranked" is an answer, a list that failed or is still loading isn't
      Map<TierList, List<Ranking>> mine = new LinkedHashMap<>();

      for (TiersView.Column col : cols) {
         if (col.profile() != null) {
            mine.put(col.list(), col.profile().rankings());
         } else if (col.state() == TiersView.State.NOT_FOUND) {
            mine.put(col.list(), List.of());
         }
      }

      Map<TierList, List<Planner.Step>> out = new LinkedHashMap<>();

      for (TiersView.Column col : cols) {
         if (col.enabled()) {
            out.put(col.list(), Planner.plan(col.list(), mine));
         }
      }

      return out;
   }

   private List<Predictor.Estimate> predict(List<TiersView.Column> cols) {
      if (cols == null) {
         return List.of();
      }

      Map<TierList, List<Ranking>> byList = new LinkedHashMap<>();

      for (TiersView.Column col : cols) {
         if (col.profile() != null && !col.profile().rankings().isEmpty()) {
            byList.put(col.list(), col.profile().rankings());
         }
      }

      try {
         return Predictor.estimate(byList, System.currentTimeMillis() / 1000L);
      } catch (RuntimeException e) {
         return List.of();
      }
   }

   private void updateLayers(float mx, float my) {
      if (this.ui != null) {
         this.syncData();
         this.view.hover(mx, my);
         if (this.chromeDirty) {
            this.chrome.canvas.clear();
            this.view.drawChrome(this.chrome.canvas);
            this.chrome.upload();
            this.chromeDirty = false;
         }

         if (this.view.needsBack()) {
            this.back.canvas.clear();
            this.view.drawBack(this.back.canvas);
            this.back.upload();
         }

         // Repaints are CPU work; no need to do them faster than about 60 Hz.
         if (this.view.needsRedraw() && Anim.now() - this.lastRedraw >= REDRAW_MS) {
            this.lastRedraw = Anim.now();
            if (this.tab == TiersScreen.Tab.SETTINGS) {
               this.view.preview = this.buildPreview();
            }

            this.ui.canvas.clear();
            this.view.drawUi(this.ui.canvas, mx, my);
            this.ui.upload();
         }
      }
   }

   public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
      float open = this.open.get();
      boolean glass = Glass.ready();
      if (glass != this.view.glass) {
         this.view.glass = glass;
         this.chromeDirty = true;
      }

      if (glass) {
         Glass.update();
         glass = Glass.ready();
      } else {
         this.renderBlurredBackground(g);
      }

      g.pose().pushMatrix();
      g.pose().identity();
      float dimTop = glass ? 0.24F : 0.3F;
      float dimBottom = glass ? 0.42F : 0.52F;
      g.fillGradient(
         0, 0, this.width, this.height, Anim.fade(-16118764, dimTop * open), Anim.fade(-16447990, dimBottom * open)
      );
      g.pose().popMatrix();
      if (this.chrome != null) {
         g.pose().pushMatrix();
         g.pose().translate(this.gx, this.gy);
         g.pose().scale(this.u, this.u);
         this.chrome.blit(g, open);
         if (glass) {
            this.lightX.set(((mouseX - this.gx) / this.u) / this.w);
            this.lightY.set(((mouseY - this.gy) / this.u) / this.h);
            Glass.draw(g, 0, 0, this.w, this.h, this.lightX.get(), this.lightY.get(), open);
         }

         if (this.back != null) {
            this.back.blit(g, Math.min(1.0F, open * 1.4F));
         }

         g.pose().popMatrix();
      }
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
      float e = this.open.get();
      float s = 0.94F + 0.06F * e;
      float rise = (1.0F - e) * 12.0F;
      float ox = this.width / 2.0F;
      float oy = this.height / 2.0F;
      int mx = Math.round((mouseX - ox) / s + ox);
      int my = Math.round((mouseY - oy - rise) / s + oy);
      float dx = (mx - this.gx) / this.u;
      float dy = (my - this.gy) / this.u;
      this.updateLayers(dx, dy);
      g.pose().pushMatrix();
      g.pose().translate(ox, oy + rise);
      g.pose().scale(s, s);
      g.pose().translate(-ox, -oy);
      super.render(g, mx, my, delta);
      if (this.ui != null) {
         g.pose().pushMatrix();
         g.pose().translate(this.gx, this.gy);
         g.pose().scale(this.u, this.u);
         this.ui.blit(g, Math.min(1.0F, e * 1.4F));
         if (this.view.caretVisible()) {
            int cx = Math.round(this.view.caretX());
            int cy = Math.round(this.view.caretY());
            g.fill(cx, cy - 8, cx + 1, cy + 8, -1);
         }

         this.renderTip(g, dx, dy);
         g.pose().popMatrix();
      }

      g.pose().popMatrix();
   }

   private void renderTip(GuiGraphics g, float mx, float my) {
      TiersView.Tip t = this.view.tipAt(mx, my);
      if (t == null) {
         this.tipKey = "";
      } else {
         String key = t.toString();
         if (!key.equals(this.tipKey)) {
            this.tip.canvas.clear();
            this.tipSize = TiersView.drawTip(this.tip.canvas, t);
            this.tip.upload();
            this.tipKey = key;
         }

         int tw = (int)Math.ceil(this.tipSize[0]);
         int th = (int)Math.ceil(this.tipSize[1]);
         float left = -this.gx / this.u;
         float right = (this.width - this.gx) / this.u;
         float top = -this.gy / this.u;
         float bottom = (this.height - this.gy) / this.u;
         int bx = Math.round(mx + 2.0F);
         int by = Math.round(my);
         if (bx + tw > right - 2.0F) {
            bx = Math.round(mx - tw - 2.0F);
         }

         bx = Math.max(Math.round(left) + 2, bx);
         by = Math.max(Math.round(top) + 2, Math.min(by, Math.round(bottom) - 2 - th));
         this.tip.blit(g, bx, by, tw, th, 1.0F);
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      return event.button() == 0 && this.view.click((float)((event.x() - this.gx) / this.u), (float)((event.y() - this.gy) / this.u))
         ? true
         : super.mouseClicked(event, doubleClick);
   }

   public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
      if (this.tab != TiersScreen.Tab.PLANNER) {
         this.view.scroll(scrollY);
         return true;
      } else {
         return super.mouseScrolled(x, y, scrollX, scrollY);
      }
   }

   public boolean charTyped(CharacterEvent event) {
      return Character.isBmpCodePoint(event.codepoint()) && this.view.charTyped((char)event.codepoint()) ? true : super.charTyped(event);
   }

   public boolean keyPressed(KeyEvent event) {
      return this.view.keyPressed(event.key(), event.hasControlDown()) ? true : super.keyPressed(event);
   }

   public boolean isPauseScreen() {
      return false;
   }

   public static void reopen() {
      Minecraft var0 = Minecraft.getInstance();
      Screen var1 = var0.screen;
      if (var1 instanceof TiersScreen) {
         var0.setScreen(new TiersScreen(((TiersScreen)var1).tab, null));
      }
   }

   public static void refreshAll() {
      TierCache.clear();
      PointsX.resetLive();
      reopen();
   }

   public enum Tab {
      PROFILE("My Tiers"),
      LOOKUP("Lookup"),
      SETTINGS("Settings"),
      PLANNER("Planner");

      final String title;

      Tab(String title) {
         this.title = title;
      }
   }
}
