package dev.multitiers.render;

public final class Anim {
   public static final Anim.Easing LINEAR = t -> t;
   public static final Anim.Easing OUT_CUBIC = t -> 1.0F - (float)Math.pow(1.0F - t, 3.0);
   public static final Anim.Easing OUT_EXPO = t -> t >= 1.0F ? 1.0F : 1.0F - (float)Math.pow(2.0, -10.0F * t);
   public static final Anim.Easing IN_OUT_CUBIC = t -> t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
   public static final Anim.Easing OUT_BACK = t -> {
      float c1 = 1.4F;
      float c3 = c1 + 1.0F;
      float u = t - 1.0F;
      return 1.0F + c3 * u * u * u + c1 * u * u;
   };

   private Anim() {
   }

   public static long now() {
      return System.nanoTime() / 1000000L;
   }

   public static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   public static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
   }

   public static int mix(int a, int b, float t) {
      t = clamp01(t);
      int aa = lerpChannel(a >>> 24, b >>> 24, t);
      int ar = lerpChannel(a >> 16 & 0xFF, b >> 16 & 0xFF, t);
      int ag = lerpChannel(a >> 8 & 0xFF, b >> 8 & 0xFF, t);
      int ab = lerpChannel(a & 0xFF, b & 0xFF, t);
      return aa << 24 | ar << 16 | ag << 8 | ab;
   }

   private static int lerpChannel(int a, int b, float t) {
      return Math.round(a + (b - a) * t);
   }

   public static int fade(int argb, float alpha) {
      int a = Math.round((argb >>> 24) * clamp01(alpha));
      return a << 24 | argb & 16777215;
   }

   public interface Easing {
      float apply(float var1);
   }

   public static final class Smooth {
      private final float halfLifeMs;
      private float value;
      private float target;
      private long last = Anim.now();

      public Smooth(float initial, float halfLifeMs) {
         this.value = this.target = initial;
         this.halfLifeMs = halfLifeMs;
      }

      public void set(float target) {
         this.target = target;
      }

      public void snap(float v) {
         this.value = this.target = v;
         this.last = Anim.now();
      }

      public float get() {
         long now = Anim.now();
         float dt = (float)Math.min(now - this.last, 100L);
         this.last = now;
         this.value = this.value + (this.target - this.value) * (1.0F - (float)Math.pow(0.5, dt / this.halfLifeMs));
         if (Math.abs(this.target - this.value) < 5.0E-4F) {
            this.value = this.target;
         }

         return this.value;
      }

      public float target() {
         return this.target;
      }
   }

   public static final class Tween {
      private float from;
      private float to;
      private float value;
      private long start;
      private long duration = 1L;
      private long delay;
      private Anim.Easing easing = Anim.OUT_CUBIC;

      public Tween(float initial) {
         this.from = this.to = this.value = initial;
      }

      public Anim.Tween to(float target, long durationMs, Anim.Easing easing) {
         return this.to(target, durationMs, 0L, easing);
      }

      public Anim.Tween to(float target, long durationMs, long delayMs, Anim.Easing easing) {
         this.from = this.get();
         this.to = target;
         this.start = Anim.now();
         this.duration = Math.max(1L, durationMs);
         this.delay = delayMs;
         this.easing = easing;
         return this;
      }

      public float get() {
         float t = (float)(Anim.now() - this.start - this.delay) / (float)this.duration;
         if (t >= 1.0F) {
            this.value = this.to;
         } else if (t <= 0.0F) {
            this.value = this.from;
         } else {
            this.value = Anim.lerp(this.from, this.to, this.easing.apply(t));
         }

         return this.value;
      }

      public boolean done() {
         return Anim.now() - this.start - this.delay >= this.duration;
      }
   }
}
