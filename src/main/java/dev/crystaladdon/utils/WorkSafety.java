package dev.crystaladdon.utils;

import dev.crystaladdon.modules.AutoCrystal;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.class_1657;
import net.minecraft.class_310;

// When building or digging on its own has to stop.
public final class WorkSafety {
   private static final class_310 mc = class_310.method_1551();

   private WorkSafety() {
   }

   // Null when there is no reason. A health or player range of 0 turns that check off.
   public static String reason(boolean inCombat, double health, double playerRange) {
      if (inCombat) {
         AutoCrystal autoCrystal = (AutoCrystal)Modules.get().get(AutoCrystal.class);
         if (autoCrystal != null && autoCrystal.getTarget() != null) {
            return "in combat";
         }
      }

      if (health > 0.0 && mc.field_1724.method_6032() + mc.field_1724.method_6067() < health) {
         return "low health";
      } else {
         if (playerRange > 0.0) {
            for (class_1657 player : mc.field_1687.method_18456()) {
               if (player != mc.field_1724
                  && !player.method_7325()
                  && !Friends.get().isFriend(player)
                  && player.method_5858(mc.field_1724) <= playerRange * playerRange) {
                  return player.method_5477().getString() + " nearby";
               }
            }
         }

         return null;
      }
   }
}
