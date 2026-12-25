package dev.crystaladdon.utils;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2338;

// The hole two marked corners stand for: their footprint, from the higher of the two downwards.
public record DigArea(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean round) {
   public static final int MAX_SIDE = 64;

   // depth counts the top layer. Corners at different heights reach at least down to the lower one.
   public static DigArea of(class_2338 first, class_2338 second, int depth, boolean round, int worldBottom) {
      int top = Math.max(first.method_10264(), second.method_10264());
      int low = Math.min(Math.min(first.method_10264(), second.method_10264()), top - Math.max(1, depth) + 1);
      return new DigArea(
         Math.min(first.method_10263(), second.method_10263()),
         Math.min(top, Math.max(low, worldBottom)),
         Math.min(first.method_10260(), second.method_10260()),
         Math.max(first.method_10263(), second.method_10263()),
         top,
         Math.max(first.method_10260(), second.method_10260()),
         round
      );
   }

   // The second corner, pulled in so that neither side gets longer than MAX_SIDE.
   public static class_2338 withinReachOf(class_2338 first, class_2338 second) {
      return new class_2338(
         near(first.method_10263(), second.method_10263()), second.method_10264(), near(first.method_10260(), second.method_10260())
      );
   }

   private static int near(int first, int second) {
      return Math.max(first - MAX_SIDE + 1, Math.min(first + MAX_SIDE - 1, second));
   }

   public int sizeX() {
      return this.maxX - this.minX + 1;
   }

   public int sizeY() {
      return this.maxY - this.minY + 1;
   }

   public int sizeZ() {
      return this.maxZ - this.minZ + 1;
   }

   // Whether a column belongs to the hole. Round takes the columns whose middle lies within the ellipse that fills the
   // footprint.
   public boolean covers(int x, int z) {
      if (x < this.minX || x > this.maxX || z < this.minZ || z > this.maxZ) {
         return false;
      } else if (!this.round) {
         return true;
      } else {
         double dx = (2.0 * x - this.minX - this.maxX) / this.sizeX();
         double dz = (2.0 * z - this.minZ - this.maxZ) / this.sizeZ();
         return dx * dx + dz * dz <= 1.0;
      }
   }

   public int columns() {
      int count = 0;

      for (int x = this.minX; x <= this.maxX; x++) {
         for (int z = this.minZ; z <= this.maxZ; z++) {
            if (this.covers(x, z)) {
               count++;
            }
         }
      }

      return count;
   }

   // The side walls seen from above, as {x1, z1, x2, z2} per block edge.
   public List<int[]> outline() {
      List<int[]> edges = new ArrayList<>();

      for (int x = this.minX; x <= this.maxX; x++) {
         for (int z = this.minZ; z <= this.maxZ; z++) {
            if (this.covers(x, z)) {
               if (!this.covers(x - 1, z)) {
                  edges.add(new int[]{x, z, x, z + 1});
               }

               if (!this.covers(x + 1, z)) {
                  edges.add(new int[]{x + 1, z, x + 1, z + 1});
               }

               if (!this.covers(x, z - 1)) {
                  edges.add(new int[]{x, z, x + 1, z});
               }

               if (!this.covers(x, z + 1)) {
                  edges.add(new int[]{x, z + 1, x + 1, z + 1});
               }
            }
         }
      }

      return edges;
   }

   public String size() {
      return this.sizeX() + " x " + this.sizeZ() + ", " + this.sizeY() + " deep";
   }
}
