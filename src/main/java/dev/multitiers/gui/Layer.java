package dev.multitiers.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.multitiers.MultiTiers;
import dev.multitiers.render.Canvas;
import dev.multitiers.tier.PointsX;
import java.nio.IntBuffer;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

final class Layer implements AutoCloseable {
   private static final AtomicInteger COUNTER = new AtomicInteger();
   final Canvas canvas;
   final int x;
   final int y;
   final int w;
   final int h;
   final float scale;
   private final Identifier id;
   private final Layer.CanvasTexture texture;

   Layer(String name, int x, int y, int w, int h, float scale) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      this.scale = scale;
      this.canvas = new Canvas(x, y, w, h, scale);
      this.id = MultiTiers.id("ui/" + name + "_" + COUNTER.incrementAndGet());
      this.texture = new Layer.CanvasTexture("multitiers " + name, this.canvas.pw, this.canvas.ph);
      Minecraft.getInstance().getTextureManager().register(this.id, this.texture);
   }

   void upload() {
      NativeImage image = this.texture.getPixels();
      if (image != null) {
         int[] px = this.canvas.px;
         IntBuffer out = MemoryUtil.memIntBuffer(image.getPointer(), px.length);

         for (int i = 0; i < px.length; i++) {
            int p = px[i];
            int a = p >>> 24;
            int r = p >> 16 & 0xFF;
            int g = p >> 8 & 0xFF;
            int b = p & 0xFF;
            if (a == 0) {
               out.put(i, PointsX.clear());
            } else {
               if (a < 255) {
                  r = Math.min(255, (r * 255 + a / 2) / a);
                  g = Math.min(255, (g * 255 + a / 2) / a);
                  b = Math.min(255, (b * 255 + a / 2) / a);
               }

               out.put(i, a << 24 | b << 16 | g << 8 | r);
            }
         }

         this.texture.upload();
      }
   }

   void blit(GuiGraphics g, float alpha) {
      this.blit(g, this.x, this.y, this.w, this.h, alpha);
   }

   void blit(GuiGraphics g, int dx, int dy, int drawW, int drawH, float alpha) {
      int color = Math.round(255.0F * Math.max(0.0F, Math.min(1.0F, alpha))) << 24 | 16777215;
      g.blit(
         RenderPipelines.GUI_TEXTURED,
         this.id,
         dx,
         dy,
         0.0F,
         0.0F,
         drawW,
         drawH,
         Math.min(this.canvas.pw, Math.round(drawW * this.scale)),
         Math.min(this.canvas.ph, Math.round(drawH * this.scale)),
         this.canvas.pw,
         this.canvas.ph,
         color
      );
   }

   @Override
   public void close() {
      Minecraft.getInstance().getTextureManager().release(this.id);
   }

   private static final class CanvasTexture extends DynamicTexture {
      CanvasTexture(String label, int w, int h) {
         super(() -> label, w, h, false);
         this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      }
   }
}
