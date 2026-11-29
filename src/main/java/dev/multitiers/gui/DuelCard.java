package dev.multitiers.gui;

import com.mojang.blaze3d.platform.Window;
import dev.multitiers.config.Config;
import dev.multitiers.render.Anim;
import dev.multitiers.tier.KitDetector;
import dev.multitiers.tier.Ranking;
import dev.multitiers.tier.TierCache;
import dev.multitiers.tier.TierList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * The opponent card: slides in from the right edge when a duel starts, stays five seconds, slides out.
 * Servers don't announce duels in any common way, so "duel" means: exactly one other armoured player nearby
 * while you're armoured too.
 */
public final class DuelCard {
   private static final long SHOW_MS = 5000L;
   private static final long SLIDE_MS = 350L;
   private static final long REMATCH_MS = 15000L;
   private static final double RANGE = 64.0;
   private static final Map<UUID, Long> SEEN = new HashMap<>();
   private static Object world;
   private static Object body;
   private static UUID candidate;
   private static Card card;

   private DuelCard() {
   }

   private static final class Card {
      final UUID id;
      final String name;
      final Supplier<PlayerSkin> skin;
      final long created = Anim.now();
      final AbstractClientPlayer target;
      long shownAt;
      long polled;
      DuelCardArt.Model model;
      Layer layer;
      float scale;

      Card(AbstractClientPlayer target) {
         this.target = target;
         this.id = target.getUUID();
         this.name = target.getGameProfile().name();
         this.skin = target::getSkin;
      }
   }

   public static void tick(Minecraft mc) {
      LocalPlayer me = mc.player;
      if (me == null || mc.level == null) {
         dismiss();
         return;
      }

      if (mc.level != world) {
         dismiss();
      }

      // A new world or a respawn usually means a new match, so the same opponent may be announced again.
      if (mc.level != world || me != body) {
         world = mc.level;
         body = me;
         SEEN.clear();
         candidate = null;
      }

      // The first hit means the fight is on: get out of the way.
      if (card != null && (me.hurtTime > 0 || card.target.hurtTime > 0)) {
         leave();
      }

      Config config = Config.get();
      if (!config.enabled || !config.duelCard || me.tickCount % 10 != 0) {
         return;
      }

      List<AbstractClientPlayer> near = others(mc);
      if (near.size() != 1 || !armoured(me) || !armoured(near.get(0))) {
         candidate = null;
         return;
      }

      AbstractClientPlayer target = near.get(0);
      UUID id = target.getUUID();
      long now = Anim.now();

      Long last = SEEN.get(id);
      if (last != null && now - last < REMATCH_MS) {
         SEEN.put(id, now);
      } else if (id.equals(candidate)) {
         // seen on two checks in a row, so not just someone passing by during a teleport
         SEEN.put(id, now);
         show(target);
      } else {
         candidate = id;
      }
   }

   private static List<AbstractClientPlayer> others(Minecraft mc) {
      List<AbstractClientPlayer> out = new ArrayList<>();

      for (AbstractClientPlayer p : mc.level.players()) {
         // version 2 UUIDs are server NPCs; anything missing from the tab list isn't a real player either
         if (p != mc.player
            && !p.isSpectator()
            && p.getUUID().version() != 2
            && mc.getConnection() != null
            && mc.getConnection().getPlayerInfo(p.getUUID()) != null
            && p.distanceToSqr(mc.player) < RANGE * RANGE) {
            out.add(p);
         }
      }

      return out;
   }

   private static boolean armoured(AbstractClientPlayer p) {
      int pieces = 0;

      for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         if (!p.getItemBySlot(slot).isEmpty()) {
            pieces++;
         }
      }

      return pieces >= 2;
   }

   /** Starts the slide out now, or drops a card that hasn't appeared yet. */
   private static void leave() {
      if (card.shownAt == 0L) {
         dismiss();
      } else {
         card.shownAt = Math.min(card.shownAt, Anim.now() - (SHOW_MS - SLIDE_MS));
      }
   }

   private static void show(AbstractClientPlayer target) {
      dismiss();
      card = new Card(target);
   }

   private static void dismiss() {
      if (card != null && card.layer != null) {
         card.layer.close();
      }

      card = null;
   }

   private static DuelCardArt.Model gather(Minecraft mc, Card c) {
      Config config = Config.get();
      List<DuelCardArt.Section> sections = new ArrayList<>();
      boolean loading = false;
      boolean failed = false;

      for (TierList list : TierList.values()) {
         if (!config.isEnabled(list)) {
            continue;
         }

         TierCache.Entry theirs = TierCache.getForPlayer(c.id, c.name, list);
         TierCache.Entry mine = TierCache.getForPlayer(mc.getGameProfile().id(), mc.getGameProfile().name(), list);
         loading |= theirs == null || theirs.state() == TierCache.State.LOADING;
         failed |= theirs != null && theirs.state() == TierCache.State.ERROR;
         if (theirs == null || theirs.profile() == null) {
            continue;
         }

         List<Ranking> rankings = theirs.profile().rankings().stream().filter(r -> config.showRetired || !r.retired()).toList();
         if (rankings.isEmpty()) {
            continue;
         }

         String kit = KitDetector.active(list);
         Ranking own = null;
         if (kit != null && mine != null && mine.profile() != null) {
            own = mine.profile()
               .rankings()
               .stream()
               .filter(r -> r.mode().equals(kit) && (config.showRetired || !r.retired()))
               .findFirst()
               .orElse(null);
         }

         sections.add(new DuelCardArt.Section(list, rankings, kit, own));
      }

      String status = loading ? "Loading tiers..." : failed ? "Tier lists unavailable" : "Not ranked anywhere";
      return new DuelCardArt.Model(c.name, sections, status, Glass.ready());
   }

   /**
    * Called right after the world is drawn. HUD mods such as Gnetum draw HUD elements into their own off-screen
    * buffer, so blurring "the screen" from inside {@link #render} would pick up an empty, black picture.
    */
   public static void captureBackdrop() {
      if (card != null && Glass.ready()) {
         Glass.update(0L);
      }
   }

   public static void render(GuiGraphics g, DeltaTracker delta) {
      Card c = card;
      Minecraft mc = Minecraft.getInstance();
      if (c == null || mc.player == null || mc.options.hideGui || mc.screen != null && !(mc.screen instanceof ChatScreen)) {
         return;
      }

      long now = Anim.now();
      if (c.model == null || now - c.polled > 150L) {
         c.polled = now;
         DuelCardArt.Model next = gather(mc, c);
         if (!next.equals(c.model)) {
            c.model = next;
            if (c.layer != null) {
               c.layer.close();
               c.layer = null;
            }
         }
      }

      // Hold back until the answers are in (or clearly slow), so the five seconds aren't spent on "Loading".
      if (c.shownAt == 0L) {
         boolean loading = c.model.status().startsWith("Loading");
         long waited = now - c.created;
         if (loading && waited < 5000L && (waited < 2000L || c.model.sections().isEmpty())) {
            return;
         }

         c.shownAt = now;
      }

      long age = now - c.shownAt;
      if (age >= SHOW_MS) {
         dismiss();
         return;
      }

      int h = DuelCardArt.height(c.model);
      Window window = mc.getWindow();
      float k = Crisp.min(window.getHeight() / 800.0F, window.getHeight() * 0.65F / h);
      if (c.layer != null && c.scale != k) {
         c.layer.close();
         c.layer = null;
      }

      if (c.layer == null) {
         c.scale = k;
         c.layer = new Layer("duel", 0, 0, DuelCardArt.W, h, k);
         DuelCardArt.draw(c.layer.canvas, c.model);
         c.layer.upload();
      }

      float u = k / window.getGuiScale();
      float in = Anim.OUT_CUBIC.apply(Anim.clamp01((float)age / SLIDE_MS));
      float out = Anim.clamp01((float)(age - (SHOW_MS - SLIDE_MS)) / SLIDE_MS);
      float shown = in * (1.0F - out * out);
      float x = g.guiWidth() - (DuelCardArt.W + 8) * u * shown + 2.0F * (1.0F - shown);
      // top corner: clear of the crosshair, the hotbar and a vanilla scoreboard
      float y = 8.0F * u;

      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(u, u);
      if (c.model.glass()) {
         // no cursor in game, so a highlight sweeps down the pane instead
         Glass.drawCard(g, DuelCardArt.W, h, 0.1F, -0.25F + 1.5F * Anim.clamp01(age / 1600.0F), 1.0F);
      }

      c.layer.blit(g, 1.0F);
      int bar = Math.round((DuelCardArt.W - 36) * (1.0F - (float)age / SHOW_MS));
      g.fill(18, h - 5, 18 + bar, h - 4, 0x80FFFFFF);
      g.pose().popMatrix();
      drawModel(g, mc, c, age, x, y, u);
   }

   private static PlayerModel wide;
   private static PlayerModel slim;

   private static void drawModel(GuiGraphics g, Minecraft mc, Card c, long age, float x, float y, float u) {
      if (wide == null) {
         wide = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
         slim = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
      }

      PlayerSkin skin = c.skin.get();
      int x0 = Math.round(x + 25 * u);
      int x1 = Math.round(x + (DuelCardArt.W - 25) * u);
      int y0 = Math.round(y + DuelCardArt.MODEL_TOP * u);
      int y1 = Math.round(y + (DuelCardArt.MODEL_TOP + DuelCardArt.MODEL_H) * u);
      float scale = 0.97F * (y1 - y0) / 2.125F;
      float yaw = age * 0.12F % 360.0F;
      g.submitSkinRenderState(
         skin.model() == PlayerModelType.SLIM ? slim : wide, skin.body().texturePath(), scale, -5.0F, yaw, -1.0625F, x0, y0, x1, y1
      );
   }
}
