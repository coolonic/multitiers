package dev.multitiers.render;

import java.util.function.IntSupplier;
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
   /** Title level of the player shown (see TierProfile.titleLevel), or -1 to just stand. */
   public IntSupplier pose = () -> -1;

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
      float lookX = Mth.clamp((float)(mouseX - cx) / (this.getWidth() * 2.0F), -1.0F, 1.0F) * 40.0F;
      float lookY = Mth.clamp((mouseY - (this.getY() + this.getHeight() * 0.35F)) / this.getHeight(), -1.0F, 1.0F) * 12.0F;

      float sway = !this.isHovered() && !this.dragging ? Mth.sin((float)age / 1500.0F) * 4.0F : 0.0F;
      float introSpin = (1.0F - Anim.OUT_EXPO.apply(Anim.clamp01((float)age / 900.0F))) * -60.0F;
      this.yaw.set(28.0F + lookX + sway + this.spin.get());
      this.pitch.set(-5.0F - lookY);
      float yawNow = this.yaw.get() + introSpin;
      PlayerSkin s = this.skin.get();
      PlayerModel model = s.model() == PlayerModelType.SLIM ? this.slim : this.wide;
      float scale = 0.97F * this.getHeight() / 2.125F * (0.85F + 0.15F * pop);
      float bob = Mth.sin((float)age / 700.0F) * 0.012F;
      pose(model, this.pose.getAsInt(), age);
      g.submitSkinRenderState(
         model, s.body().texturePath(), scale, this.pitch.get(), yawNow, -1.0625F + bob, this.getX(), this.getY(), this.getRight(), this.getBottom()
      );
   }

   /**
    * One stance per title. Angles are radians: negative x swings a limb forward and up; positive z lifts the
    * right arm out to the side, negative z the left.
    */
   private static void pose(PlayerModel model, int title, long age) {
      model.resetPose();
      float breathe = Mth.sin(age / 600.0F) * 0.04F;
      switch (title) {
         case 0 -> { // Rookie: head down a little
            model.head.xRot = 0.25F;
            arms(model, 0.0F, 0.0F, 0.07F + breathe, 0.0F, 0.0F, -0.07F - breathe);
         }
         case 1 -> { // Novice: waving
            model.head.zRot = 0.08F;
            arms(model, 0.0F, 0.0F, 2.5F + Mth.sin(age / 160.0F) * 0.3F, 0.0F, 0.0F, -0.07F);
         }
         case 2 -> // Cadet: salute
            arms(model, -2.3F + breathe, -0.65F, 0.1F, 0.0F, 0.0F, -0.07F);
         case 3 -> // Specialist: arms folded
            arms(model, -0.8F + breathe, -0.8F, 0.0F, -1.0F + breathe, 0.8F, 0.0F);
         case 4 -> { // Ace: fighting stance
            arms(model, -1.5F + breathe, -0.15F, 0.1F, -0.55F, 0.0F, -0.35F);
            model.rightLeg.xRot = 0.3F;
            model.leftLeg.xRot = -0.3F;
         }
         case 5 -> { // Master: fist in the air, hand on hip
            model.head.xRot = -0.15F;
            arms(model, -2.9F + breathe, 0.0F, 0.15F, 0.0F, 0.0F, -0.55F);
         }
         case 6 -> { // Grandmaster: both arms up
            model.head.xRot = -0.25F;
            arms(model, 0.0F, 0.0F, 2.6F + breathe, 0.0F, 0.0F, -2.6F - breathe);
            model.rightLeg.zRot = 0.1F;
            model.leftLeg.zRot = -0.1F;
         }
         default -> arms(model, 0.0F, 0.0F, 0.05F + breathe, 0.0F, 0.0F, -0.05F - breathe);
      }
   }

   private static void arms(PlayerModel model, float rx, float ry, float rz, float lx, float ly, float lz) {
      model.rightArm.xRot = rx;
      model.rightArm.yRot = ry;
      model.rightArm.zRot = rz;
      model.leftArm.xRot = lx;
      model.leftArm.yRot = ly;
      model.leftArm.zRot = lz;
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
