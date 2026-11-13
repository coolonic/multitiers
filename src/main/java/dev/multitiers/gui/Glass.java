package dev.multitiers.gui;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.multitiers.MultiTiers;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;

/**
 * Real frosted glass: every frame the live game image is copied through our own multi-pass gaussian blur
 * (not Minecraft's menu blur) and a custom shader composites it inside a rounded rectangle with refraction,
 * chromatic split, tint, specular rim and grain. Falls back cleanly if anything fails to initialise.
 */
public final class Glass {
   private static final Identifier TEX_ID = MultiTiers.id("ui/glass_blur");
   private static final int PASSES = 4;
   private static boolean tried;
   private static boolean ok;
   private static RenderPipeline blurPipeline;
   private static RenderPipeline quadPipeline;
   private static final TextureTarget[] targets = new TextureTarget[PASSES];
   private static final GpuBuffer[] params = new GpuBuffer[PASSES];
   private static BlurTexture texture;
   private static int fw = -1;
   private static int fh = -1;

   private Glass() {
   }

   /** True when the glass pipeline compiled and is usable. Safe to call every frame. */
   public static boolean ready() {
      if (!tried) {
         tried = true;

         try {
            init();
            ok = true;
         } catch (Throwable t) {
            fail("init", t);
         }
      }

      return ok;
   }

   private static void init() {
      blurPipeline = RenderPipelines.register(
         RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
            .withLocation(MultiTiers.id("pipeline/glass_blur"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(MultiTiers.id("core/glass_blur"))
            .withSampler("InSampler")
            .withUniform("GlassBlur", UniformType.UNIFORM_BUFFER)
            .build()
      );
      quadPipeline = RenderPipelines.register(
         RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(MultiTiers.id("pipeline/glass"))
            .withVertexShader(MultiTiers.id("core/glass"))
            .withFragmentShader(MultiTiers.id("core/glass"))
            .build()
      );
      if (!RenderSystem.getDevice().precompilePipeline(blurPipeline).isValid()) {
         throw new IllegalStateException("glass blur pipeline did not compile");
      }

      if (!RenderSystem.getDevice().precompilePipeline(quadPipeline).isValid()) {
         throw new IllegalStateException("glass composite pipeline did not compile");
      }
   }

   private static void fail(String stage, Throwable t) {
      ok = false;
      MultiTiers.LOGGER.error("Glass renderer disabled ({}), falling back to the plain panel", stage, t);
   }

   private static void ensureTargets(int w, int h) {
      if (w == fw && h == fh && targets[0] != null) {
         return;
      }

      fw = w;
      fh = h;

      for (int i = 0; i < PASSES; i++) {
         int div = i < 2 ? 2 : 4;
         int tw = Math.max(1, w / div);
         int th = Math.max(1, h / div);
         if (targets[i] == null) {
            targets[i] = new TextureTarget("multitiers glass " + i, tw, th, false);
         } else {
            targets[i].resize(tw, th);
         }

         if (params[i] != null) {
            params[i].close();
         }

         float scale = Math.max(0.75F, Math.min(2.0F, h / 1080.0F));
         boolean horizontal = (i & 1) == 0;

         try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder b = Std140Builder.onStack(stack, 16);
            b.putVec4(horizontal ? 1.0F : 0.0F, horizontal ? 0.0F : 1.0F, 1.5F * scale, 0.0F);
            ByteBuffer data = b.get();
            params[i] = RenderSystem.getDevice().createBuffer(() -> "multitiers glass blur params", GpuBuffer.USAGE_UNIFORM, data);
         }
      }

      if (texture == null) {
         texture = new BlurTexture();
         texture.set(targets[PASSES - 1]);
         Minecraft.getInstance().getTextureManager().register(TEX_ID, texture);
      } else {
         texture.set(targets[PASSES - 1]);
      }
   }

   /** Re-blur the current game frame. Call once per frame before {@link #draw}. */
   public static void update() {
      if (!ready()) {
         return;
      }

      try {
         RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
         ensureTargets(main.width, main.height);
         GpuTextureView src = main.getColorTextureView();

         for (int i = 0; i < PASSES; i++) {
            pass(src, targets[i], params[i]);
            src = targets[i].getColorTextureView();
         }
      } catch (Throwable t) {
         fail("blur", t);
      }
   }

   private static void pass(GpuTextureView src, RenderTarget dst, GpuBuffer ubo) {
      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

      try (RenderPass rp = encoder.createRenderPass(() -> "multitiers glass blur", dst.getColorTextureView(), OptionalInt.empty())) {
         rp.setPipeline(blurPipeline);
         rp.setUniform("GlassBlur", ubo);
         rp.bindTexture("InSampler", src, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
         rp.draw(0, 3);
      }
   }

   /**
    * Draw the glass panel covering the given rectangle (in the current GUI pose space).
    *
    * @param radiusPx corner radius in framebuffer pixels
    * @param refractPx edge refraction strength in framebuffer pixels
    */
   public static void draw(GuiGraphics g, int x, int y, int w, int h, float radiusPx, float refractPx, boolean light, float alpha) {
      if (!ok || texture == null) {
         return;
      }

      int a = Math.round(255.0F * Math.max(0.0F, Math.min(1.0F, alpha)));
      int r = Math.max(0, Math.min(255, Math.round(radiusPx)));
      int gch = Math.max(0, Math.min(255, Math.round(refractPx)));
      int b = light ? 255 : 0;
      int color = a << 24 | r << 16 | gch << 8 | b;
      g.blit(quadPipeline, TEX_ID, x, y, 0.0F, 0.0F, w, h, 1, 1, 1, 1, color);
   }

   /** Exposes the blurred render target to the texture manager without ever owning (closing) it. */
   private static final class BlurTexture extends AbstractTexture {
      void set(RenderTarget target) {
         this.texture = target.getColorTexture();
         this.textureView = target.getColorTextureView();
         this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      }

      @Override
      public void close() {
         this.texture = null;
         this.textureView = null;
      }
   }
}
