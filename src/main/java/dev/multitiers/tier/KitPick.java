package dev.multitiers.tier;

import java.lang.reflect.Field;
import java.util.Map;

final class KitPick {
   static boolean mainConflict;
   static boolean subConflict;
   static int nullTicks;

   private KitPick() {
   }

   static KitDetector.Kit pickMain(KitDetector.Kit var0, KitDetector.Kit var1) {
      if (var1 != null && var1.name().equals("SMP")) {
         return var0;
      } else if (var0 == null) {
         return var1;
      } else {
         if (var0 != var1) {
            mainConflict = true;
         }

         return var0;
      }
   }

   static KitDetector.Kit pickSub(KitDetector.Kit var0, KitDetector.Kit var1) {
      if (var0 == null) {
         return var1;
      } else {
         if (var0 != var1) {
            subConflict = true;
         }

         return var0;
      }
   }

   private static void forget(boolean var0) {
      try {
         Field var1 = KitDetector.class.getDeclaredField("ACTIVE");
         var1.setAccessible(true);
         Map var2 = (Map)var1.get(null);
         if (var0) {
            var2.remove(TierList.SUBTIERS);
         } else {
            var2.keySet().removeIf(var0x -> var0x != TierList.SUBTIERS);
         }
      } catch (Throwable var3) {
      }
   }

   static KitDetector.Kit finMain(KitDetector.Kit var0) {
      boolean var1 = mainConflict;
      mainConflict = false;
      if (var1) {
         forget(false);
         nullTicks = 0;
         return null;
      } else {
         if (var0 == null) {
            if (++nullTicks == 40) {
               forget(false);
            }
         } else {
            nullTicks = 0;
         }

         return var0;
      }
   }

   static KitDetector.Kit finSub(KitDetector.Kit var0) {
      boolean var1 = subConflict;
      subConflict = false;
      if (var1) {
         forget(true);
         return null;
      } else {
         return var0;
      }
   }

   static boolean anyActive() {
      try {
         Field var0 = KitDetector.class.getDeclaredField("ACTIVE");
         var0.setAccessible(true);
         return !((Map)var0.get(null)).isEmpty();
      } catch (Throwable var1) {
         return false;
      }
   }

   static boolean fallbackAllowed(boolean var0) {
      return var0;
   }
}
