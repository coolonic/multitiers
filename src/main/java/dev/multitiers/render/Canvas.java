package dev.multitiers.render;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public final class Canvas {
   public static final int LEFT = 0;
   public static final int CENTER = 1;
   public static final int RIGHT = 2;
   public final int pw;
   public final int ph;
   public final float scale;
   public final int[] px;
   private final float originX;
   private final float originY;
   private float tx;
   private float ty;
   private int cx0;
   private int cy0;
   private int cx1;
   private int cy1;
   private final Deque<float[]> stack = new ArrayDeque<>();

   public Canvas(float originX, float originY, int logicalW, int logicalH, float scale) {
      this.originX = originX;
      this.originY = originY;
      this.scale = scale;
      this.pw = Math.max(1, Math.round(logicalW * scale));
      this.ph = Math.max(1, Math.round(logicalH * scale));
      this.px = new int[this.pw * this.ph];
      this.clear();
   }

   public void clear() {
      Arrays.fill(this.px, 0);
      this.tx = this.ty = 0.0F;
      this.cx0 = this.cy0 = 0;
      this.cx1 = this.pw;
      this.cy1 = this.ph;
      this.stack.clear();
   }

   public void save() {
      this.stack.push(new float[]{this.tx, this.ty, this.cx0, this.cy0, this.cx1, this.cy1});
   }

   public void restore() {
      float[] s = this.stack.pop();
      this.tx = s[0];
      this.ty = s[1];
      this.cx0 = (int)s[2];
      this.cy0 = (int)s[3];
      this.cx1 = (int)s[4];
      this.cy1 = (int)s[5];
   }

   public void translate(float dx, float dy) {
      this.tx += dx;
      this.ty += dy;
   }

   public void clip(float x, float y, float w, float h) {
      this.cx0 = Math.max(this.cx0, (int)Math.floor(this.X(x)));
      this.cy0 = Math.max(this.cy0, (int)Math.floor(this.Y(y)));
      this.cx1 = Math.min(this.cx1, (int)Math.ceil(this.X(x + w)));
      this.cy1 = Math.min(this.cy1, (int)Math.ceil(this.Y(y + h)));
   }

   private float X(float x) {
      return (x + this.tx - this.originX) * this.scale;
   }

   private float Y(float y) {
      return (y + this.ty - this.originY) * this.scale;
   }

   public void fillRRect(float x, float y, float w, float h, float r, int color) {
      this.rrect(x, y, w, h, r, 0.0F, color, color);
   }

   public void fillRRect(float x, float y, float w, float h, float r, int top, int bottom) {
      this.rrect(x, y, w, h, r, 0.0F, top, bottom);
   }

   public void strokeRRect(float x, float y, float w, float h, float r, float thickness, int color) {
      this.rrect(x, y, w, h, r, thickness, color, color);
   }

   public void strokeRRect(float x, float y, float w, float h, float r, float thickness, int top, int bottom) {
      this.rrect(x, y, w, h, r, thickness, top, bottom);
   }

   /** An ellipse that fades smoothly from {@code color} at the centre to nothing at its edge. */
   public void softEllipse(float cx, float cy, float rx, float ry, int color) {
      float mx = this.X(cx);
      float my = this.Y(cy);
      float ex = rx * this.scale;
      float ey = ry * this.scale;
      int alpha = color >>> 24;
      if (alpha != 0 && ex > 0.0F && ey > 0.0F) {
         for (int y = Math.max(this.cy0, (int)Math.floor(my - ey)); y < Math.min(this.cy1, (int)Math.ceil(my + ey)); y++) {
            float dy = (y + 0.5F - my) / ey;

            for (int x = Math.max(this.cx0, (int)Math.floor(mx - ex)); x < Math.min(this.cx1, (int)Math.ceil(mx + ex)); x++) {
               float dx = (x + 0.5F - mx) / ex;
               float fade = 1.0F - (dx * dx + dy * dy);
               if (fade > 0.0F) {
                  int a = Math.round(alpha * fade * fade);
                  if (a > 0) {
                     this.blend(y * this.pw + x, color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, a);
                  }
               }
            }
         }
      }
   }

   public void fillCircle(float cx, float cy, float radius, int color) {
      this.rrect(cx - radius, cy - radius, radius * 2.0F, radius * 2.0F, radius, 0.0F, color, color);
   }

   private void rrect(float x, float y, float w, float h, float r, float thick, int top, int bottom) {
      if (!(w <= 0.0F) && !(h <= 0.0F) && (top >>> 24 != 0 || bottom >>> 24 != 0)) {
         float var9 = this.X(x);
         float var10 = this.Y(y);
         float var11 = w * this.scale;
         float var12 = h * this.scale;
         float var13 = var9 + var11;
         float var14 = var10 + var12;
         float var15 = Math.min(r * this.scale, Math.min(var11, var12) / 2.0F);
         float var16 = thick * this.scale;
         boolean var17 = var16 > 0.0F;
         float var18 = var11 / 2.0F;
         float var19 = var12 / 2.0F;
         float var20 = var9 + var18;
         float var21 = var10 + var19;
         float var22 = var18 - var15;
         float var23 = var19 - var15;
         float var24 = var18 - var16;
         float var25 = var19 - var16;
         float var26 = Math.max(0.0F, var15 - var16);
         float var27 = var24 - var26;
         float var28 = var25 - var26;
         boolean var29 = var17 && var24 > 0.0F && var25 > 0.0F;
         int var30 = Math.max(this.cy0, (int)Math.floor(var10));
         int var31 = Math.min(this.cy1, (int)Math.ceil(var14));
         int var32 = Math.max(this.cx0, (int)Math.floor(var9));
         int var33 = Math.min(this.cx1, (int)Math.ceil(var13));
         if (var32 < var33) {
            int var34 = var17 ? (int)Math.ceil(var16) + 2 : 2;
            int var35 = (int)Math.ceil(var15 + (var17 ? var16 : 0.0F)) + 2;
            int var36 = (int)Math.floor(var9);
            int var37 = (int)Math.ceil(var13);

            for (int var38 = var30; var38 < var31; var38++) {
               float var39 = var38 + 0.5F;
               int var40 = mixColor(top, bottom, (var39 - var10) / var12);
               int var41 = var40 >>> 24;
               if (var41 != 0) {
                  int var42 = var40 >> 16 & 0xFF;
                  int var43 = var40 >> 8 & 0xFF;
                  int var44 = var40 & 0xFF;
                  boolean var45 = var39 - 0.5F >= var10 && var39 + 0.5F <= var14;
                  boolean var46 = var39 < var10 + var15 + 1.0F || var39 > var14 - var15 - 1.0F;
                  boolean var47 = var17 && var45 && (var39 + 0.5F <= var10 + var16 || var39 - 0.5F >= var14 - var16) && !var46;
                  boolean var48 = !var45 || var17 && !var47 && (var39 - 0.5F < var10 + var16 || var39 + 0.5F > var14 - var16);
                  int var49 = var46 ? var35 : var34;
                  int var50 = var38 * this.pw;
                  if (var48) {
                     for (int var57 = var32; var57 < var33; var57++) {
                        this.sdfPixel(
                           var50 + var57, var57 + 0.5F, var39, var20, var21, var22, var23, var15, var27, var28, var26, var29, var17, var42, var43, var44, var41
                        );
                     }
                  } else {
                     int var51 = Math.min(var33, var36 + var49);
                     int var52 = Math.max(var51, var37 - var49);

                     for (int var53 = var32; var53 < var51; var53++) {
                        this.sdfPixel(
                           var50 + var53, var53 + 0.5F, var39, var20, var21, var22, var23, var15, var27, var28, var26, var29, var17, var42, var43, var44, var41
                        );
                     }

                     for (int var58 = Math.max(var52, var32); var58 < var33; var58++) {
                        this.sdfPixel(
                           var50 + var58, var58 + 0.5F, var39, var20, var21, var22, var23, var15, var27, var28, var26, var29, var17, var42, var43, var44, var41
                        );
                     }

                     if (!var17 || var47) {
                        int var59 = Math.max(var32, var51);
                        int var54 = Math.min(var33, var52);
                        if (var59 < var54) {
                           this.span(var50 + var59, var50 + var54, var42, var43, var44, var41);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void sdfPixel(
      int idx,
      float pxc,
      float pyc,
      float mx,
      float my,
      float bx,
      float by,
      float R,
      float ibx,
      float iby,
      float iR,
      boolean hasInner,
      boolean ring,
      int cr,
      int cg,
      int cb,
      int ca
   ) {
      float qx = Math.abs(pxc - mx) - bx;
      float qy = Math.abs(pyc - my) - by;
      float d = dist(qx, qy) - R;
      float cov = 0.5F - d;
      if (!(cov <= 0.0F)) {
         if (cov > 1.0F) {
            cov = 1.0F;
         }

         if (ring && hasInner) {
            float iqx = Math.abs(pxc - mx) - ibx;
            float iqy = Math.abs(pyc - my) - iby;
            float ic = 0.5F - (dist(iqx, iqy) - iR);
            if (ic >= 1.0F) {
               return;
            }

            if (ic > 0.0F) {
               cov *= 1.0F - ic;
            }
         }

         int a = Math.round(ca * cov);
         if (a > 0) {
            this.blend(idx, cr, cg, cb, a);
         }
      }
   }

   private static float dist(float qx, float qy) {
      float ox = Math.max(qx, 0.0F);
      float oy = Math.max(qy, 0.0F);
      float outside = ox > 0.0F && oy > 0.0F ? (float)Math.sqrt(ox * ox + oy * oy) : ox + oy;
      return outside + Math.min(Math.max(qx, qy), 0.0F);
   }

   private void span(int from, int to, int r, int g, int b, int a) {
      if (a >= 255) {
         Arrays.fill(this.px, from, to, 0xFF000000 | r << 16 | g << 8 | b);
      } else {
         int inv = 255 - a;
         int sr = r * a;
         int sg = g * a;
         int sb = b * a;

         for (int i = from; i < to; i++) {
            int d = this.px[i];
            int nr = (sr + (d >> 16 & 0xFF) * inv + 127) / 255;
            int ng = (sg + (d >> 8 & 0xFF) * inv + 127) / 255;
            int nb = (sb + (d & 0xFF) * inv + 127) / 255;
            int na = a + ((d >>> 24) * inv + 127) / 255;
            this.px[i] = na << 24 | nr << 16 | ng << 8 | nb;
         }
      }
   }

   private void blend(int idx, int r, int g, int b, int a) {
      if (a >= 255) {
         this.px[idx] = 0xFF000000 | r << 16 | g << 8 | b;
      } else {
         int d = this.px[idx];
         int inv = 255 - a;
         int nr = (r * a + (d >> 16 & 0xFF) * inv + 127) / 255;
         int ng = (g * a + (d >> 8 & 0xFF) * inv + 127) / 255;
         int nb = (b * a + (d & 0xFF) * inv + 127) / 255;
         int na = a + ((d >>> 24) * inv + 127) / 255;
         this.px[idx] = na << 24 | nr << 16 | ng << 8 | nb;
      }
   }

   public void shadow(float x, float y, float w, float h, float r, float blur, int color, float dy) {
      if (color >>> 24 != 0) {
         float var9 = this.X(x);
         float var10 = this.Y(y);
         float var11 = w * this.scale;
         float var12 = h * this.scale;
         float var13 = Math.min(r * this.scale, Math.min(var11, var12) / 2.0F);
         float var14 = blur * this.scale;
         float var15 = dy * this.scale;
         float var16 = var11 / 2.0F;
         float var17 = var12 / 2.0F;
         float var18 = var9 + var16;
         float var19 = var10 + var17;
         float var20 = var16 - var13;
         float var21 = var17 - var13;
         int var22 = (int)Math.ceil(var14 * 1.1F + Math.abs(var15)) + 2;
         int var23 = Math.max(this.cy0, (int)Math.floor(var10) - var22);
         int var24 = Math.min(this.cy1, (int)Math.ceil(var10 + var12) + var22);
         int var25 = Math.max(this.cx0, (int)Math.floor(var9) - var22);
         int var26 = Math.min(this.cx1, (int)Math.ceil(var9 + var11) + var22);
         int var27 = color >> 16 & 0xFF;
         int var28 = color >> 8 & 0xFF;
         int var29 = color & 0xFF;
         int var30 = color >>> 24;
         int var31 = (int)Math.floor(var9);
         int var32 = (int)Math.ceil(var9 + var11);

         for (int var33 = var23; var33 < var24; var33++) {
            float var34 = var33 + 0.5F;
            boolean var35 = var34 > var10 + var13 + 1.0F && var34 < var10 + var12 - var13 - 1.0F;
            int var36 = var35 ? Math.min(var26, var31 + 2) : var26;
            int var37 = var35 ? Math.max(var36, var32 - 2) : var26;
            int var38 = var33 * this.pw;

            for (int var39 = var25; var39 < var36; var39++) {
               this.shadowPixel(var38 + var39, var39 + 0.5F, var34, var18, var19, var20, var21, var13, var14, var15, var27, var28, var29, var30);
            }

            for (int var42 = Math.max(var37, var25); var42 < var26; var42++) {
               this.shadowPixel(var38 + var42, var42 + 0.5F, var34, var18, var19, var20, var21, var13, var14, var15, var27, var28, var29, var30);
            }
         }
      }
   }

   private void shadowPixel(int idx, float pc, float yc, float mx, float my, float bx, float by, float R, float B, float off, int cr, int cg, int cb, int ca) {
      float outsideCov = 0.5F + (dist(Math.abs(pc - mx) - bx, Math.abs(yc - my) - by) - R);
      if (!(outsideCov <= 0.0F)) {
         if (outsideCov > 1.0F) {
            outsideCov = 1.0F;
         }

         float d = dist(Math.abs(pc - mx) - bx, Math.abs(yc - (my + off)) - by) - R;
         float s = (d + B * 0.3F) / (B * 1.3F);
         if (!(s >= 1.0F)) {
            if (s < 0.0F) {
               s = 0.0F;
            }

            float f = 1.0F - s * s * (3.0F - 2.0F * s);
            int a = Math.round(ca * f * f * outsideCov);
            if (a > 0) {
               this.blend(idx, cr, cg, cb, a);
            }
         }
      }
   }

   public float textWidth(String s, Fonts.Weight weight, float size) {
      return s.isEmpty() ? 0.0F : Fonts.get(s, weight, size * this.scale).advance() / this.scale;
   }

   public float text(String s, Fonts.Weight weight, float size, float x, float cy, int color, int align) {
      if (!s.isEmpty() && color >>> 24 != 0) {
         Fonts.Run var8 = Fonts.get(s, weight, size * this.scale);
         float var9 = var8.advance() / this.scale;
         if (align == 1) {
            x -= var9 / 2.0F;
         } else if (align == 2) {
            x -= var9;
         }

         int var10 = Math.round(this.X(x)) - 2;
         int var11 = Math.round(this.Y(cy) + 0.36F * size * this.scale) - var8.baseline();
         this.blitMask(var8, var10, var11, color);
         return var9;
      } else {
         return 0.0F;
      }
   }

   public float text(String s, Fonts.Weight weight, float size, float x, float cy, int color) {
      return this.text(s, weight, size, x, cy, color, 0);
   }

   public String fit(String s, Fonts.Weight weight, float size, float maxW) {
      if (this.textWidth(s, weight, size) <= maxW) {
         return s;
      } else {
         int n = s.length();

         while (n > 1 && this.textWidth(s.substring(0, n) + "…", weight, size) > maxW) {
            n--;
         }

         return s.substring(0, n) + "…";
      }
   }

   private void blitMask(Fonts.Run run, int dx, int dy, int color) {
      int ca = color >>> 24;
      int cr = color >> 16 & 0xFF;
      int cg = color >> 8 & 0xFF;
      int cb = color & 0xFF;
      byte[] m = run.mask();
      int x0 = Math.max(dx, this.cx0);
      int x1 = Math.min(dx + run.w(), this.cx1);
      int y0 = Math.max(dy, this.cy0);
      int y1 = Math.min(dy + run.h(), this.cy1);

      for (int y = y0; y < y1; y++) {
         int mrow = (y - dy) * run.w() - dx;
         int row = y * this.pw;

         for (int x = x0; x < x1; x++) {
            int cov = m[mrow + x] & 255;
            if (cov != 0) {
               int a = (Fonts.GAMMA[cov] * ca + 127) / 255;
               if (a > 0) {
                  this.blend(row + x, cr, cg, cb, a);
               }
            }
         }
      }
   }

   public void image(Img img, float x, float y, float w, float h, float alpha) {
      if (img != null && !(alpha <= 0.0F)) {
         float fx0 = this.X(x);
         float fy0 = this.Y(y);
         int dw = Math.max(1, Math.round(w * this.scale));
         int dh = Math.max(1, Math.round(h * this.scale));
         int dx0 = Math.round(fx0);
         int dy0 = Math.round(fy0);
         int n = Math.max(1, Math.min(4, (int)Math.ceil(Math.max((float)img.w() / dw, (float)img.h() / dh))));
         int a255 = Math.round(255.0F * Math.min(1.0F, alpha));

         for (int j = 0; j < dh; j++) {
            int py = dy0 + j;
            if (py >= this.cy0 && py < this.cy1) {
               for (int i = 0; i < dw; i++) {
                  int pxl = dx0 + i;
                  if (pxl >= this.cx0 && pxl < this.cx1) {
                     float sa = 0.0F;
                     float sr = 0.0F;
                     float sg = 0.0F;
                     float sb = 0.0F;

                     for (int sj = 0; sj < n; sj++) {
                        for (int si = 0; si < n; si++) {
                           float u = (i + (si + 0.5F) / n) / dw * img.w() - 0.5F;
                           float v = (j + (sj + 0.5F) / n) / dh * img.h() - 0.5F;
                           int x0 = (int)Math.floor(u);
                           int y0 = (int)Math.floor(v);
                           float fu = u - x0;
                           float fv = v - y0;

                           for (int k = 0; k < 4; k++) {
                              int ix = clampi(x0 + (k & 1), img.w());
                              int iy = clampi(y0 + (k >> 1), img.h());
                              float wgt = ((k & 1) == 0 ? 1.0F - fu : fu) * (k >> 1 == 0 ? 1.0F - fv : fv);
                              int c = img.argb()[iy * img.w() + ix];
                              float a = (c >>> 24) * wgt;
                              sa += a;
                              sr += (c >> 16 & 0xFF) * a;
                              sg += (c >> 8 & 0xFF) * a;
                              sb += (c & 0xFF) * a;
                           }
                        }
                     }

                     float cnt = n * n;
                     if (!(sa <= 0.5F)) {
                        int a = Math.round(sa / cnt * a255 / 255.0F);
                        int r = Math.round(sr / sa);
                        int g = Math.round(sg / sa);
                        int b = Math.round(sb / sa);
                        this.blend(py * this.pw + pxl, r, g, b, a);
                     }
                  }
               }
            }
         }
      }
   }

   private static int clampi(int v, int size) {
      return v < 0 ? 0 : Math.min(v, size - 1);
   }

   public static int mixColor(int a, int b, float t) {
      return a == b ? a : Anim.mix(a, b, t);
   }
}
