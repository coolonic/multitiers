package dev.multitiers.gui;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.multitiers.MultiTiers;
import dev.multitiers.render.Anim;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import net.minecraft.client.renderer.texture.AbstractTexture;
import com.mojang.blaze3d.shaders.UniformType;
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.resources.Identifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.pipeline.TextureTarget;
import org.lwjgl.system.MemoryStack;

public final class Glass {
   private static final Identifier TEX_ID = MultiTiers.id("ui/glass_blur");
   private static final int PASSES = 4;
   private static boolean tried;
   private static boolean ok;
   private static RenderPipeline blurPipeline;
   private static RenderPipeline quadPipeline;
   private static RenderPipeline cardPipeline;
   private static final TextureTarget[] targets = new TextureTarget[4];
   private static final GpuBuffer[] params = new GpuBuffer[4];
   private static Glass.BlurTexture texture;
   private static int fw = -1;
   private static int fh = -1;
   private static final long BLUR_MS = 33L;
   private static long lastBlur;

   private Glass() {
   }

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
         RenderPipeline.builder(new Snippet[]{RenderPipelines.POST_PROCESSING_SNIPPET})
            .withLocation(MultiTiers.id("pipeline/glass_blur"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(MultiTiers.id("core/glass_blur"))
            .withSampler("InSampler")
            .withUniform("GlassBlur", UniformType.UNIFORM_BUFFER)
            .build()
      );
      quadPipeline = RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
            .withLocation(MultiTiers.id("pipeline/glass"))
            .withVertexShader(MultiTiers.id("core/glass"))
            .withFragmentShader(MultiTiers.id("core/glass"))
            .build()
      );
      // Same shader, told the pane is narrow so corners and edges keep their size.
      cardPipeline = RenderPipelines.register(
         RenderPipeline.builder(new Snippet[]{RenderPipelines.GUI_TEXTURED_SNIPPET, RenderPipelines.GLOBALS_SNIPPET})
            .withLocation(MultiTiers.id("pipeline/glass_card"))
            .withVertexShader(MultiTiers.id("core/glass"))
            .withFragmentShader(MultiTiers.id("core/glass"))
            .withShaderDefine("DESIGN_W", (float)DuelCardArt.W)
            .build()
      );
      if (!RenderSystem.getDevice().precompilePipeline(cardPipeline).isValid()) {
         throw new IllegalStateException("glass card pipeline did not compile");
      }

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
      if (w != fw || h != fh || targets[0] == null) {
         fw = w;
         fh = h;

         for (int i = 0; i < 4; i++) {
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
            MemoryStack stack = MemoryStack.stackPush();

            try {
               Std140Builder b = Std140Builder.onStack(stack, 16);
               b.putVec4(horizontal ? 1.0F : 0.0F, horizontal ? 0.0F : 1.0F, 1.5F * scale, 0.0F);
               ByteBuffer data = b.get();
               params[i] = RenderSystem.getDevice().createBuffer(() -> "multitiers glass blur params", 128, data);
            } catch (Throwable var12) {
               if (stack != null) {
                  try {
                     stack.close();
                  } catch (Throwable var11) {
                     var12.addSuppressed(var11);
                  }
               }

               throw var12;
            }

            if (stack != null) {
               stack.close();
            }
         }

         if (texture == null) {
            texture = new Glass.BlurTexture();
            texture.set(targets[3]);
            Minecraft.getInstance().getTextureManager().register(TEX_ID, texture);
         } else {
            texture.set(targets[3]);
         }
      }
   }

   public static void update() {
      update(BLUR_MS);
   }

   /** The in-game card passes 0: the camera moves behind it, so the blur has to follow every frame. */
   static void update(long minIntervalMs) {
      if (ready()) {
         try {
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            // The backdrop is soft enough that refreshing it at 30 Hz is plenty.
            long now = Anim.now();
            if (main.width == fw && main.height == fh && now - lastBlur < minIntervalMs) {
               return;
            }

            lastBlur = now;
            ensureTargets(main.width, main.height);
            GpuTextureView src = main.getColorTextureView();

            for (int i = 0; i < 4; i++) {
               pass(src, targets[i], params[i]);
               src = targets[i].getColorTextureView();
            }
         } catch (Throwable t) {
            fail("blur", t);
         }
      }
   }

   private static void pass(GpuTextureView src, RenderTarget dst, GpuBuffer ubo) {
      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      RenderPass rp = encoder.createRenderPass(() -> "multitiers glass blur", dst.getColorTextureView(), OptionalInt.empty());

      try {
         rp.setPipeline(blurPipeline);
         rp.setUniform("GlassBlur", ubo);
         rp.bindTexture("InSampler", src, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
         rp.draw(0, 3);
      } catch (Throwable var8) {
         if (rp != null) {
            try {
               rp.close();
            } catch (Throwable var7) {
               var8.addSuppressed(var7);
            }
         }

         throw var8;
      }

      if (rp != null) {
         rp.close();
      }
   }

   /** mouseX/mouseY are relative to the panel: 0..1 inside it. They travel to the shader in the red and green channels. */
   public static void draw(GuiGraphics g, int x, int y, int w, int h, float mouseX, float mouseY, float alpha) {
      draw(g, quadPipeline, x, y, w, h, mouseX, mouseY, alpha);
   }

   static void drawCard(GuiGraphics g, int w, int h, float lightX, float lightY, float alpha) {
      draw(g, cardPipeline, 0, 0, w, h, lightX, lightY, alpha);
   }

   private static void draw(
      GuiGraphics g, RenderPipeline pipeline, int x, int y, int w, int h, float mouseX, float mouseY, float alpha
   ) {
      if (ok && texture != null) {
         int a = Math.round(255.0F * Anim.clamp01(alpha));
         int r = Math.round(255.0F * Anim.clamp01((mouseX + 0.25F) / 1.5F));
         int gch = Math.round(255.0F * Anim.clamp01((mouseY + 0.25F) / 1.5F));
         int color = a << 24 | r << 16 | gch << 8;
         g.blit(pipeline, TEX_ID, x, y, 0.0F, 0.0F, w, h, 1, 1, 1, 1, color);
      }
   }

   private static final class BlurTexture extends AbstractTexture {
      void set(RenderTarget target) {
         this.texture = target.getColorTexture();
         this.textureView = target.getColorTextureView();
         this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      }

      public void close() {
         this.texture = null;
         this.textureView = null;
      }
   }
}
