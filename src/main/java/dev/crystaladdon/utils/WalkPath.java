package dev.crystaladdon.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_3486;
import net.minecraft.class_4770;

// Finds a way on foot over the blocks as they stand: steps, one-block jumps and drops, never through or right next to
// anything that hurts. Every spot is the block your feet are in.
public final class WalkPath {
   private static final class_310 mc = class_310.method_1551();
   private static final int SPOT_LIMIT = 3000;
   // Higher than this needs a jump, and higher than a full block cannot be jumped onto.
   private static final double STEP = 0.6;
   private static final double JUMP = 1.0;

   private WalkPath() {
   }

   // The spots from the first step to the nearest one that is good enough, empty when that is where you stand, null when
   // no way leads to one.
   public static List<class_2338> find(class_2338 from, int maxDrop, Predicate<class_2338> goal) {
      Map<class_2338, class_2338> cameFrom = new HashMap<>();
      ArrayDeque<class_2338> open = new ArrayDeque<>();
      cameFrom.put(from, from);
      open.add(from);

      while (!open.isEmpty()) {
         class_2338 spot = open.poll();
         if (goal.test(spot)) {
            return back(cameFrom, from, spot);
         }

         if (cameFrom.size() < SPOT_LIMIT) {
            for (class_2350 way : class_2350.class_2353.field_11062) {
               class_2338 next = step(spot, way, maxDrop);
               if (next != null && cameFrom.putIfAbsent(next, spot) == null) {
                  open.add(next);
               }
            }
         }
      }

      return null;
   }

   private static List<class_2338> back(Map<class_2338, class_2338> cameFrom, class_2338 from, class_2338 to) {
      List<class_2338> path = new ArrayList<>();

      for (class_2338 spot = to; !spot.equals(from); spot = cameFrom.get(spot)) {
         path.add(spot);
      }

      Collections.reverse(path);
      return path;
   }

   private static class_2338 step(class_2338 spot, class_2350 way, int maxDrop) {
      class_2338 ahead = spot.method_10093(way);
      if (!free(ahead.method_10084())) {
         return null;
      } else if (top(ahead) > STEP) {
         class_2338 onto = ahead.method_10084();
         return top(ahead) <= JUMP && free(spot.method_10086(2)) && free(onto.method_10084()) && safe(onto) ? onto : null;
      } else {
         for (int drop = 0; drop <= maxDrop; drop++) {
            class_2338 feet = ahead.method_10087(drop);
            if (!safe(feet)) {
               return null;
            }

            if (standable(feet)) {
               return feet;
            }
         }

         return null;
      }
   }

   // Something to stand on under these feet, or water to swim in.
   private static boolean standable(class_2338 feet) {
      double floor = top(feet.method_10074());
      return top(feet) > 0.0 || floor > 0.0 && floor <= JUMP || water(feet);
   }

   private static boolean safe(class_2338 feet) {
      if (hurts(feet) || hurts(feet.method_10084()) || hurts(feet.method_10074())) {
         return false;
      } else {
         for (class_2350 side : class_2350.class_2353.field_11062) {
            if (hurts(feet.method_10093(side)) || hurts(feet.method_10093(side).method_10084())) {
               return false;
            }
         }

         return true;
      }
   }

   private static boolean free(class_2338 pos) {
      return top(pos) == 0.0;
   }

   // How high the block reaches for someone walking against it, 0 when it is walked through.
   public static double top(class_2338 pos) {
      class_265 shape = mc.field_1687.method_8320(pos).method_26220(mc.field_1687, pos);
      return shape.method_1110() ? 0.0 : shape.method_1105(class_2350.class_2351.field_11052);
   }

   public static boolean water(class_2338 pos) {
      return mc.field_1687.method_8320(pos).method_26227().method_15767(class_3486.field_15517);
   }

   public static boolean hurts(class_2338 pos) {
      class_2680 state = mc.field_1687.method_8320(pos);
      class_2248 block = state.method_26204();
      return state.method_26227().method_15767(class_3486.field_15518)
         || block instanceof class_4770
         || block == class_2246.field_10092
         || block == class_2246.field_10029
         || block == class_2246.field_16999
         || block == class_2246.field_27879
         || block == class_2246.field_10606
         || block == class_2246.field_17350
         || block == class_2246.field_23860;
   }

   // What is wrong with falling from above this block, null when nothing is.
   public static String dangerBelow(class_2338 pos, int maxDrop) {
      for (int fall = 1; fall <= maxDrop; fall++) {
         class_2338 cell = pos.method_10087(fall);
         if (hurts(cell)) {
            return "lava, fire or something else that hurts is below";
         }

         if (top(cell) > 0.0 || water(cell)) {
            return null;
         }
      }

      return "it goes down more than " + maxDrop + " blocks there";
   }
}
