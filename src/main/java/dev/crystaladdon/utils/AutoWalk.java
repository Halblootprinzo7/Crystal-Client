package dev.crystaladdon.utils;

import net.minecraft.class_10185;
import net.minecraft.class_241;
import net.minecraft.class_3532;

// Walks for a module by holding the movement keys, the way you would: relative to where your camera looks, without
// turning it. Keys are held for one tick at a time, and any movement key of your own takes over at once.
public final class AutoWalk {
   private static final double DIAGONAL = Math.sqrt(0.5);
   private static boolean held;
   private static int forward;
   private static int left;
   private static boolean jump;

   private AutoWalk() {
   }

   // The keys that lead closest to a horizontal direction for a camera yaw: {forward, left}, each -1, 0 or 1.
   static int[] keysTowards(double dx, double dz, double cameraYaw) {
      double yaw = Math.toDegrees(Math.atan2(-dx, dz));
      int eighth = Math.floorMod((int)Math.round(class_3532.method_15338(yaw - cameraYaw) / 45.0), 8);
      int ahead = eighth == 0 || eighth == 1 || eighth == 7 ? 1 : (eighth >= 3 && eighth <= 5 ? -1 : 0);
      int side = eighth >= 1 && eighth <= 3 ? -1 : (eighth >= 5 ? 1 : 0);
      return new int[]{ahead, side};
   }

   // The horizontal direction those keys really move in, as a unit vector {x, z}: up to 22.5 degrees off the wish.
   static double[] directionOf(int[] keys, double cameraYaw) {
      double radians = Math.toRadians(cameraYaw);
      double scale = keys[0] != 0 && keys[1] != 0 ? DIAGONAL : 1.0;
      double sin = Math.sin(radians);
      double cos = Math.cos(radians);
      return new double[]{(keys[1] * cos - keys[0] * sin) * scale, (keys[0] * cos + keys[1] * sin) * scale};
   }

   public static double[] direction(double dx, double dz, double cameraYaw) {
      return directionOf(keysTowards(dx, dz, cameraYaw), cameraYaw);
   }

   public static void hold(double dx, double dz, double cameraYaw, boolean jumping) {
      int[] keys = keysTowards(dx, dz, cameraYaw);
      forward = keys[0];
      left = keys[1];
      jump = jumping;
      held = true;
   }

   public static void release() {
      held = false;
   }

   // Called as vanilla reads the movement keys. Null leaves them as they are.
   public static class_10185 take(class_10185 own) {
      if (!held) {
         return null;
      } else {
         held = false;
         return own.comp_3159() || own.comp_3160() || own.comp_3161() || own.comp_3162() || own.comp_3164()
            ? null
            : new class_10185(forward > 0, forward < 0, left > 0, left < 0, own.comp_3163() || jump, false, own.comp_3165());
      }
   }

   // As vanilla's KeyboardInput works it out from the same keys.
   public static class_241 movement(class_10185 keys) {
      return new class_241(axis(keys.comp_3161(), keys.comp_3162()), axis(keys.comp_3159(), keys.comp_3160())).method_35581();
   }

   private static float axis(boolean positive, boolean negative) {
      return positive == negative ? 0.0F : (positive ? 1.0F : -1.0F);
   }
}
