package dev.multitiers.render;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

public class SkinModel3D extends AbstractWidget {
   private static final float DEFAULT_PITCH = -5.0F;
   private static final float DEFAULT_YAW = 28.0F;
   private final PlayerModel wide;
   private final PlayerModel slim;
   private final Supplier<PlayerSkin> skin;
   private final long born = Util.getMillis();
   private final Anim.Smooth yaw = new Anim.Smooth(-32.0F, 90.0F);
   private final Anim.Smooth pitch = new Anim.Smooth(-5.0F, 90.0F);
   private final Anim.Smooth spin = new Anim.Smooth(0.0F, 140.0F);
   private boolean dragging;

   public SkinModel3D(int width, int height, EntityModelSet models, Supplier<PlayerSkin> skin) {
      super(0, 0, width, height, CommonComponents.EMPTY);
      this.wide = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
      this.slim = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
      this.skin = skin;
   }

   protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
      long age = Util.getMillis() - this.born;
      float pop = Anim.OUT_BACK.apply(Anim.clamp01((float)age / 520.0F));
      int cx = this.getX() + this.getWidth() / 2;
      float lookX = 0.0F;
      float lookY = 0.0F;
      if (this.isHovered() || this.dragging) {
         lookX = Mth.clamp((float)(mouseX - cx) / this.getWidth(), -1.5F, 1.5F) * 34.0F;
         lookY = Mth.clamp((mouseY - (this.getY() + this.getHeight() * 0.35F)) / this.getHeight(), -1.0F, 1.0F) * 12.0F;
      }

      float sway = !this.isHovered() && !this.dragging ? Mth.sin((float)age / 1500.0F) * 12.0F : 0.0F;
      float introSpin = (1.0F - Anim.OUT_EXPO.apply(Anim.clamp01((float)age / 900.0F))) * -60.0F;
      this.yaw.set(28.0F + lookX + sway + this.spin.get());
      this.pitch.set(-5.0F - lookY);
      float yawNow = this.yaw.get() + introSpin;
      PlayerSkin s = this.skin.get();
      PlayerModel model = s.model() == PlayerModelType.SLIM ? this.slim : this.wide;
      float scale = 0.97F * this.getHeight() / 2.125F * (0.85F + 0.15F * pop);
      float bob = Mth.sin((float)age / 700.0F) * 0.012F;
      g.submitSkinRenderState(
         model, s.body().texturePath(), scale, this.pitch.get(), yawNow, -1.0625F + bob, this.getX(), this.getY(), this.getRight(), this.getBottom()
      );
   }

   protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
      this.dragging = true;
      this.spin.snap(this.spin.get() + (float)dragX * 2.5F);
   }

   public void onRelease(MouseButtonEvent event) {
      this.dragging = false;
      this.spin.set(0.0F);
   }

   protected void updateWidgetNarration(NarrationElementOutput output) {
   }
}
