package dev.multitiers.tier;

/**
 * Settles on one kit when the inventory rules are checked. Two different matches mean the gear is ambiguous (a lobby,
 * a creative inventory), and then no kit is claimed at all.
 */
final class KitPick {
   /** Checks (about half a second apart) without any kit before the last one is forgotten. */
   private static final int FORGET_AFTER = 40;
   private static boolean mainConflict;
   private static boolean subConflict;
   private static int emptyChecks;

   private KitPick() {
   }

   static KitDetector.Kit pickMain(KitDetector.Kit chosen, KitDetector.Kit match) {
      // SMP is deliberately never picked here (behaviour carried over from earlier versions)
      if (match == KitDetector.Kit.SMP) {
         return chosen;
      } else if (chosen == null) {
         return match;
      }

      mainConflict |= chosen != match;
      return chosen;
   }

   static KitDetector.Kit pickSub(KitDetector.Kit chosen, KitDetector.Kit match) {
      if (chosen == null) {
         return match;
      }

      subConflict |= chosen != match;
      return chosen;
   }

   static KitDetector.Kit finishMain(KitDetector.Kit chosen) {
      if (mainConflict) {
         mainConflict = false;
         emptyChecks = 0;
         KitDetector.forget(false);
         return null;
      }

      if (chosen != null) {
         emptyChecks = 0;
      } else if (++emptyChecks == FORGET_AFTER) {
         KitDetector.forget(false);
      }

      return chosen;
   }

   static KitDetector.Kit finishSub(KitDetector.Kit chosen) {
      if (subConflict) {
         subConflict = false;
         KitDetector.forget(true);
         return null;
      }

      return chosen;
   }
}
