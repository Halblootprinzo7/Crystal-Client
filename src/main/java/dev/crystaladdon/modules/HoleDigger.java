package dev.crystaladdon.modules;

import dev.crystaladdon.CrystalAddon;
import dev.crystaladdon.CrystalModule;
import dev.crystaladdon.mixin.InteractionManagerAccessor;
import dev.crystaladdon.utils.AimUtils;
import dev.crystaladdon.utils.AutoWalk;
import dev.crystaladdon.utils.ClickGate;
import dev.crystaladdon.utils.DigArea;
import dev.crystaladdon.utils.HotbarSwap;
import dev.crystaladdon.utils.InventoryGuard;
import dev.crystaladdon.utils.LegitPlace;
import dev.crystaladdon.utils.TurnProgress;
import dev.crystaladdon.utils.VanillaLimits;
import dev.crystaladdon.utils.WalkPath;
import dev.crystaladdon.utils.WorkSafety;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.meteor.KeyEvent;
import meteordevelopment.meteorclient.events.meteor.MouseClickEvent;
import meteordevelopment.meteorclient.events.meteor.MouseScrollEvent;
import meteordevelopment.meteorclient.events.render.Render2DEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent.Pre;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.renderer.text.TextRenderer;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.KeybindSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.meteorclient.utils.world.BlockUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.class_1268;
import net.minecraft.class_1799;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_2346;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_239.class_240;
import net.minecraft.class_2404;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_3486;
import net.minecraft.class_3532;
import net.minecraft.class_3959;
import net.minecraft.class_3959.class_242;
import net.minecraft.class_3959.class_3960;
import net.minecraft.class_3965;
import net.minecraft.class_9334;

public class HoleDigger extends CrystalModule {
   private static final Object TURN_OWNER = new Object();
   // Below the 50 the other modules turn with: a fight or a totem comes first.
   private static final int TURN_PRIORITY = 40;
   private static final int NONE = -1;
   private static final int WORN = -2;
   private static final int TRIES_PER_TICK = 24;
   private static final int RESCAN_TICKS = 10;
   private static final int PUT_BACK_LIMIT = 3;
   private static final int KEPT_SHOWN = 512;
   private static final int GOALS_PER_SEARCH = 200;
   private static final int RAYS_PER_SEARCH = 1500;
   // As hard as a rail, the hardest of what lies on top of blocks.
   private static final float SOFT = 0.7F;
   private static final double FLAT = 0.2;
   private static final int CROSSHAIR_GAP = 16;
   private static boolean holdsMining;
   private final SettingGroup sgSelect = this.settings.getDefaultGroup();
   private final SettingGroup sgDig = this.settings.createGroup("Digging");
   private final SettingGroup sgSafety = this.settings.createGroup("Safety");
   private final SettingGroup sgRender = this.settings.createGroup("Render");
   private final Setting<Keybind> selectBind = this.sgSelect
      .add(
         new KeybindSetting.Builder()
            .name("select-key")
            .description("Look at a block and press it: once for the first corner, once more for the corner across from it. A third press starts over. Hold it and turn the mouse wheel to make the hole deeper or shallower.")
            .defaultValue(Keybind.fromKey(75))
            .build()
      );
   private final Setting<Keybind> digBind = this.sgSelect
      .add(
         new KeybindSetting.Builder()
            .name("dig-key")
            .description("Starts digging the marked hole, and stops it again.")
            .defaultValue(Keybind.fromKey(74))
            .build()
      );
   private final Setting<Integer> depth = this.sgSelect
      .add(
         new IntSetting.Builder()
            .name("depth")
            .description("How many blocks deep, counted from the higher of the two corners. If the corners are further apart in height than this, the hole reaches down to the lower one.")
            .defaultValue(5)
            .range(1, 128)
            .sliderRange(1, 32)
            .build()
      );
   private final Setting<HoleDigger.Shape> shape = this.sgSelect
      .add(
         new EnumSetting.Builder<HoleDigger.Shape>()
            .name("shape")
            .description("Box digs the whole rectangle between the corners, Round the circle or oval that fits into it.")
            .defaultValue(HoleDigger.Shape.Box)
            .build()
      );
   private final Setting<Double> selectRange = this.sgSelect
      .add(
         new DoubleSetting.Builder()
            .name("select-range")
            .description("How far away you can mark a corner.")
            .defaultValue(64.0)
            .range(5.0, 128.0)
            .sliderRange(5.0, 128.0)
            .build()
      );
   private final Setting<Double> range = this.sgDig
      .add(
         new DoubleSetting.Builder()
            .name("range")
            .description("How far you dig from. Never further than the server's block reach.")
            .defaultValue(4.5)
            .min(1.0)
            .sliderRange(1.0, 6.0)
            .build()
      );
   private final Setting<Boolean> autoWalk = this.sgDig
      .add(
         new BoolSetting.Builder()
            .name("auto-walk")
            .description("Walk to the next block when none is in reach. Uses your movement keys and leaves your camera alone; pressing one yourself takes over. Never walks into lava or fire, or off a drop higher than max-drop.")
            .defaultValue(true)
            .build()
      );
   private final Setting<Boolean> autoTool = this.sgDig
      .add(
         new BoolSetting.Builder()
            .name("auto-tool")
            .description("Take the fastest tool from the hotbar for every block.")
            .defaultValue(true)
            .build()
      );
   private final Setting<Integer> keepDurability = this.sgDig
      .add(
         new IntSetting.Builder()
            .name("keep-durability")
            .description("Stop digging when the tool for the next block has this many uses left or fewer. 0 uses tools until they break.")
            .defaultValue(10)
            .min(0)
            .sliderRange(0, 100)
            .build()
      );
   private final Setting<Integer> maxSeconds = this.sgDig
      .add(
         new IntSetting.Builder()
            .name("max-seconds-per-block")
            .description("Leave blocks standing that would take longer than this with the tools in your hotbar, like obsidian without a diamond pickaxe. 0 digs everything.")
            .defaultValue(30)
            .min(0)
            .sliderRange(0, 120)
            .build()
      );
   private final Setting<Boolean> skipContents = this.sgDig
      .add(
         new BoolSetting.Builder()
            .name("skip-containers")
            .description("Leave chests, furnaces, spawners and every other block with contents of its own standing.")
            .defaultValue(true)
            .build()
      );
   private final Setting<Boolean> onlyInView = this.sgDig
      .add(
         new BoolSetting.Builder()
            .name("only-in-view")
            .description("Only dig what lies within Stealth's view-angle of your camera. Off, the head is turned to every block of the hole by itself; the camera stays where you put it either way.")
            .defaultValue(false)
            .build()
      );
   private final Setting<Boolean> avoidLava = this.sgSafety
      .add(
         new BoolSetting.Builder()
            .name("avoid-lava")
            .description("Leave blocks standing that touch lava, so none runs into the hole.")
            .defaultValue(true)
            .build()
      );
   private final Setting<Boolean> avoidWater = this.sgSafety
      .add(
         new BoolSetting.Builder()
            .name("avoid-water")
            .description("Leave blocks standing that touch water.")
            .defaultValue(false)
            .build()
      );
   private final Setting<Integer> maxDrop = this.sgSafety
      .add(
         new IntSetting.Builder()
            .name("max-drop")
            .description("Never dig away the ground under you, or walk on, where you would fall further than this. 3 is the most that does no damage.")
            .defaultValue(3)
            .range(1, 10)
            .sliderRange(1, 10)
            .build()
      );
   private final Setting<Boolean> pauseInCombat = this.sgSafety
      .add(
         new BoolSetting.Builder()
            .name("pause-in-combat")
            .description("Stop digging while Auto Crystal has a target.")
            .defaultValue(true)
            .build()
      );
   private final Setting<Double> pauseHealth = this.sgSafety
      .add(
         new DoubleSetting.Builder()
            .name("pause-below-health")
            .description("Stop digging while health plus absorption is below this. 0 turns it off.")
            .defaultValue(8.0)
            .min(0.0)
            .sliderMax(36.0)
            .build()
      );
   private final Setting<Double> pausePlayerRange = this.sgSafety
      .add(
         new DoubleSetting.Builder()
            .name("pause-player-range")
            .description("Stop digging while a player who is not a friend is this close. 0 turns it off.")
            .defaultValue(0.0)
            .min(0.0)
            .sliderMax(64.0)
            .build()
      );
   private final Setting<Boolean> showText = this.sgRender
      .add(
         new BoolSetting.Builder()
            .name("show-text")
            .description("Show the size of the hole and how far it is under the crosshair.")
            .defaultValue(true)
            .build()
      );
   private final Setting<SettingColor> sideColor = this.sgRender
      .add(
         new ColorSetting.Builder()
            .name("side-color")
            .description("Side colour of the marked hole.")
            .defaultValue(new SettingColor(120, 160, 255, 35))
            .build()
      );
   private final Setting<SettingColor> lineColor = this.sgRender
      .add(
         new ColorSetting.Builder()
            .name("line-color")
            .description("Line colour of the marked hole, and colour of the text.")
            .defaultValue(new SettingColor(140, 180, 255, 230))
            .build()
      );
   private final Setting<SettingColor> blockColor = this.sgRender
      .add(
         new ColorSetting.Builder()
            .name("block-color")
            .description("Colour of the block that is being dug, and of the one a corner would go to.")
            .defaultValue(new SettingColor(120, 255, 160, 90))
            .build()
      );
   private final Setting<SettingColor> keptColor = this.sgRender
      .add(
         new ColorSetting.Builder()
            .name("kept-color")
            .description("Colour of blocks that are left standing.")
            .defaultValue(new SettingColor(255, 90, 60, 70))
            .build()
      );
   private final TurnProgress turn = TurnProgress.SHARED;
   private class_2338 first;
   private class_2338 second;
   private class_2338 hover;
   private Object markedWorld;
   private boolean scrolled;
   // What the marked corners give right now, and what is drawn of it.
   private DigArea shown;
   private int shownColumns;
   private List<int[]> shownOutline = List.of();
   private boolean digging;
   private DigArea area;
   private int[] untouched = new int[0];
   private int total;
   private int layer;
   // The lowest layer dug so far. Going back up for leftovers does not make the ones in between undone.
   private int lowest;
   private int blocksLeft;
   // Set when what lies on top of the hole hides all that is in reach.
   private boolean clearTop;
   private List<class_2338> left = List.of();
   private Map<HoleDigger.Cell, Integer> kept = new EnumMap<>(HoleDigger.Cell.class);
   private Set<class_2338> keptBlocks = new HashSet<>();
   // Blocks that cannot be dug from anywhere, and why.
   private final Map<class_2338, HoleDigger.Cell> givenUp = new HashMap<>();
   private final Map<class_2338, Integer> broken = new HashMap<>();
   private boolean rescan;
   private int nextScan;
   private HoleDigger.Target target;
   private class_2680 targetWas;
   private int dug;
   private int ticks;
   private int airTicks;
   private int blockedTicks;
   // The way to the next spot to dig from, null while none is being walked.
   private List<class_2338> path;
   private int pathTicks;
   private int searchAgainAt;
   // Spots walked to since the last block that turned out not to have one in sight after all.
   private final Set<class_2338> triedSpots = new HashSet<>();
   private int retriedAt;
   private boolean outOfView;
   private String pauseReason;
   private String stallReason;
   private int stallTicks;

   public HoleDigger() {
      super(CrystalAddon.CATEGORY, "hole-digger", "Digs out a hole on its own. Mark two corners in the world first, the preview shows what will be dug.");
   }

   // Whether the block being mined is this module's this tick, so vanilla must not let go of it.
   public static boolean holdsMining() {
      return holdsMining;
   }

   public void onActivate() {
      this.ticks = 0;
      this.scrolled = false;
      if (this.first == null) {
         this.info("Look at a block and press %s to mark the first corner.", new Object[]{this.selectBind.get()});
      }
   }

   public void onDeactivate() {
      this.stop();
      this.hover = null;
   }

   @EventHandler
   private void onGameLeft(GameLeftEvent event) {
      this.stop();
      this.unmark();
   }

   private void unmark() {
      this.first = null;
      this.second = null;
      this.hover = null;
      this.markedWorld = null;
      this.updateShown();
   }

   private void stop() {
      this.letGo();
      this.digging = false;
      this.left = List.of();
      this.keptBlocks = new HashSet<>();
      this.pauseReason = null;
      this.stallReason = null;
      AutoWalk.release();
   }

   private void letGo() {
      holdsMining = false;
      this.blockedTicks = 0;
      if (this.target != null) {
         this.target = null;
         this.turn.reset(TURN_OWNER);
      }
   }

   @EventHandler
   private void onKey(KeyEvent event) {
      if (this.mc.field_1755 == null && this.pressed(event.action, this.selectBind.get().matches(event.input), this.digBind.get().matches(event.input))) {
         event.cancel();
      }
   }

   @EventHandler
   private void onMouse(MouseClickEvent event) {
      if (this.mc.field_1755 == null && this.pressed(event.action, this.selectBind.get().matches(event.input), this.digBind.get().matches(event.input))) {
         event.cancel();
      }
   }

   // A corner is set as the key comes up: until then it may still be held for the mouse wheel.
   private boolean pressed(KeyAction action, boolean select, boolean dig) {
      if (this.mc.field_1724 == null || this.mc.field_1687 == null) {
         return false;
      } else if (select) {
         if (action == KeyAction.Press) {
            this.scrolled = false;
         } else if (action == KeyAction.Release && !this.scrolled) {
            this.mark();
         }

         // The release still has to reach the game: a key that never comes up stays held for it.
         return action != KeyAction.Release;
      } else if (dig && action == KeyAction.Press) {
         this.toggleDigging();
         return true;
      } else {
         return false;
      }
   }

   @EventHandler
   private void onScroll(MouseScrollEvent event) {
      if (this.mc.field_1755 == null && !this.digging && event.value != 0.0 && this.selectBind.get().isPressed()) {
         this.scrolled = true;
         this.depth.set(Math.max(1, Math.min(128, this.depth.get() + (event.value > 0.0 ? 1 : -1))));
         event.cancel();
      }
   }

   private void mark() {
      if (this.digging) {
         this.warning("Still digging. Press %s to stop before you mark a new hole.", new Object[]{this.digBind.get()});
      } else {
         class_2338 looked = this.lookedAt();
         if (looked == null) {
            this.warning("Look at a block to mark a corner.", new Object[0]);
         } else if (this.first == null || this.second != null || this.markedWorld != this.mc.field_1687) {
            this.first = looked.method_10062();
            this.second = null;
            this.keptBlocks = new HashSet<>();
            this.markedWorld = this.mc.field_1687;
            this.info("First corner: %s. Now the corner across from it.", new Object[]{at(this.first)});
         } else {
            this.second = DigArea.withinReachOf(this.first, looked);
            this.updateShown();
            this.info(
               "Marked %s: %d blocks. %s starts digging.", new Object[]{this.shown.size(), this.shownColumns * this.shown.sizeY(), this.digBind.get()}
            );
            if (!this.second.equals(looked)) {
               this.warning("A side can be %d blocks at most, the hole ends there.", new Object[]{DigArea.MAX_SIDE});
            }
         }
      }
   }

   // The block under your crosshair. Through grass, snow or a carpet it is the ground below that is meant.
   private class_2338 lookedAt() {
      class_2338 looked = AimUtils.lookingAt(this.selectRange.get());
      if (looked != null) {
         // Two down at most, for tall grass.
         for (int down = 0; down <= 2; down++) {
            if (WalkPath.top(looked.method_10087(down)) >= FLAT) {
               return looked.method_10087(down);
            }
         }
      }

      return looked;
   }

   private static String at(class_2338 pos) {
      return pos.method_10263() + " " + pos.method_10264() + " " + pos.method_10260();
   }

   private DigArea markedArea(class_2338 across) {
      return DigArea.of(this.first, across, this.depth.get(), this.shape.get() == HoleDigger.Shape.Round, this.mc.field_1687.method_31607());
   }

   private void updateShown() {
      DigArea now = null;
      if (this.first != null) {
         class_2338 across = this.second != null ? this.second : (this.hover != null ? DigArea.withinReachOf(this.first, this.hover) : this.first);
         now = this.markedArea(across);
      }

      if (now == null || !now.equals(this.shown)) {
         this.shown = now;
         this.shownColumns = now == null ? 0 : now.columns();
         this.shownOutline = now == null || !now.round() ? List.of() : now.outline();
      }
   }

   private void toggleDigging() {
      if (this.digging) {
         int open = this.blocksLeft;
         this.stop();
         this.info("Stopped, %d blocks left. %s goes on.", new Object[]{open, this.digBind.get()});
      } else if (this.first == null || this.second == null) {
         this.warning("Mark both corners first: look at a block and press %s.", new Object[]{this.selectBind.get()});
      } else {
         this.begin(this.markedArea(this.second));
         if (this.total == 0) {
            this.digging = false;
            this.info("There is nothing to dig in there.", new Object[0]);
         } else {
            this.info("Digging %s: %d blocks.", new Object[]{this.area.size(), this.total});
         }
      }
   }

   private void begin(DigArea wanted) {
      this.stop();
      this.area = wanted;
      this.untouched = new int[wanted.sizeY()];
      this.total = 0;
      class_2338.class_2339 cell = new class_2338.class_2339();

      for (int y = wanted.minY(); y <= wanted.maxY(); y++) {
         for (int x = wanted.minX(); x <= wanted.maxX(); x++) {
            for (int z = wanted.minZ(); z <= wanted.maxZ(); z++) {
               if (wanted.covers(x, z)) {
                  class_2680 state = this.mc.field_1687.method_8320(cell.method_10103(x, y, z));
                  if (solidForDigging(state) && (this.creative() || state.method_26214(this.mc.field_1687, cell) >= 0.0F)) {
                     this.untouched[y - wanted.minY()]++;
                     this.total++;
                  }
               }
            }
         }
      }

      this.layer = wanted.maxY() + 1;
      this.lowest = this.layer;
      this.blocksLeft = this.total;
      this.clearTop = false;
      this.dug = 0;
      this.givenUp.clear();
      this.broken.clear();
      this.rescan = true;
      this.stallTicks = 0;
      this.path = null;
      this.searchAgainAt = 0;
      this.triedSpots.clear();
      this.retriedAt = 0;
      this.outOfView = false;
      this.digging = true;
   }

   @EventHandler
   private void onTick(Pre event) {
      holdsMining = false;
      AutoWalk.release();
      if (this.mc.field_1724 != null && this.mc.field_1687 != null && this.mc.field_1761 != null) {
         this.ticks++;
         if (this.markedWorld != null && this.markedWorld != this.mc.field_1687) {
            this.stop();
            this.unmark();
         }

         this.hover = this.digging || this.second != null ? null : this.lookedAt();
         this.updateShown();
         if (this.digging) {
            this.airTicks = this.mc.field_1724.method_24828() || this.mc.field_1724.method_31549().field_7479 ? 0 : this.airTicks + 1;
            if (this.mc.field_1755 != null || !InventoryGuard.inventoryFree() || Stealth.handsBusy() || this.ownClick()) {
               this.letGo();
            } else if (!this.heldForSafety()) {
               this.dig();
            }
         }
      }
   }

   // Your own mouse buttons come first: the head goes back to your camera and the digging waits.
   private boolean ownClick() {
      return this.mc.field_1690.field_1886.method_1434() || this.mc.field_1690.field_1904.method_1434() || TurnProgress.ownClickPending();
   }

   private boolean heldForSafety() {
      String reason = this.mc.field_1724.method_5765()
         ? "riding"
         : WorkSafety.reason(this.pauseInCombat.get(), this.pauseHealth.get(), this.pausePlayerRange.get());
      if (reason != null) {
         this.letGo();
         if (this.pauseReason == null) {
            this.info("Pausing: %s.", new Object[]{reason});
         }
      }

      this.pauseReason = reason;
      return reason != null;
   }

   private void dig() {
      DigArea wanted = this.markedArea(this.second);
      if (!wanted.equals(this.area)) {
         // Depth or shape was changed on the way: the same corners, counted again.
         this.begin(wanted);
      }

      if (this.target == null) {
         if (this.rescan || this.ticks >= this.nextScan) {
            this.scan();
         }

         if (this.left.isEmpty()) {
            return;
         }

         // Falling onto the next layer takes a moment, and in the air mining is five times slower.
         if (this.airTicks == 0 || this.airTicks > 20 || this.mc.field_1724.method_5799()) {
            this.target = this.pick();
         }
      }

      if (this.target != null) {
         this.stallTicks = 0;
         this.stallReason = null;
         this.triedSpots.clear();
         this.path = null;
         this.work();
      } else if (!this.clearTop && this.airTicks == 0 && this.layer == this.area.maxY() && this.path == null) {
         this.clearTop = true;
         this.rescan = true;
      } else {
         this.approach();
      }
   }

   // The highest layer that still has something to dig. Looked for from just above the last one, since layers further up
   // are done; before the hole counts as finished every layer is checked once more, for sand that fell in and blocks the
   // server put back.
   private void scan() {
      this.rescan = false;
      this.nextScan = this.ticks + RESCAN_TICKS;
      int top = this.area.maxY() + (this.clearTop ? 1 : 0);
      int start = Math.min(top, this.layer + 2);
      if (!this.scanDown(start) && (start == top || !this.scanDown(top))) {
         if (!this.givenUp.isEmpty() && this.dug > this.retriedAt) {
            // What was dug since may have opened a way to them.
            this.retriedAt = this.dug;
            this.givenUp.clear();
            this.rescan = true;
         } else {
            this.finish();
         }
      }
   }

   private boolean scanDown(int from) {
      this.kept = new EnumMap<>(HoleDigger.Cell.class);
      this.keptBlocks = new HashSet<>();
      Map<class_2680, Boolean> tooHard = new HashMap<>();

      for (int y = from; y >= this.area.minY(); y--) {
         List<class_2338> open = new ArrayList<>();

         for (int x = this.area.minX(); x <= this.area.maxX(); x++) {
            for (int z = this.area.minZ(); z <= this.area.maxZ(); z++) {
               if (this.area.covers(x, z)) {
                  class_2338 pos = new class_2338(x, y, z);
                  class_2680 state = this.mc.field_1687.method_8320(pos);
                  HoleDigger.Cell cell = y > this.area.maxY() ? this.onTop(pos, state, tooHard) : this.cell(pos, state, tooHard);
                  if (cell == HoleDigger.Cell.DIG) {
                     open.add(pos);
                  } else if (cell.label != null && y <= this.area.maxY()) {
                     this.kept.merge(cell, 1, Integer::sum);
                     if (this.keptBlocks.size() < KEPT_SHOWN) {
                        this.keptBlocks.add(pos);
                     }
                  }
               }
            }
         }

         if (!open.isEmpty()) {
            this.layer = y;
            this.lowest = Math.min(this.lowest, y);
            this.left = open;
            if (y <= this.area.maxY()) {
               this.blocksLeft = open.size();

               for (int below = this.area.minY(); below < this.lowest; below++) {
                  this.blocksLeft += this.untouched[below - this.area.minY()];
               }
            }

            return true;
         }
      }

      this.left = List.of();
      return false;
   }

   // Something a pickaxe can hit: not air, not a fluid.
   private static boolean solidForDigging(class_2680 state) {
      return !state.method_26215() && !(state.method_26204() instanceof class_2404);
   }

   // Grass, snow, carpets, torches on top of the hole: they hide the block under them and pop off with it anyway.
   private HoleDigger.Cell onTop(class_2338 pos, class_2680 state, Map<class_2680, Boolean> tooHard) {
      if (solidForDigging(state)
         && !state.method_27852(class_2246.field_10243)
         && !state.method_31709()
         && state.method_26214(this.mc.field_1687, pos) >= 0.0F
         && state.method_26214(this.mc.field_1687, pos) <= SOFT
         && WalkPath.top(pos) < 1.0
         && this.cell(pos, state, tooHard) == HoleDigger.Cell.DIG) {
         class_2338 under = pos.method_10074();
         return this.cell(under, this.mc.field_1687.method_8320(under), tooHard);
      } else {
         return HoleDigger.Cell.EMPTY;
      }
   }

   private HoleDigger.Cell cell(class_2338 pos, class_2680 state, Map<class_2680, Boolean> tooHard) {
      if (state.method_27852(class_2246.field_10243)) {
         // A chunk the server has not sent: walk there, what is in it shows then.
         return HoleDigger.Cell.DIG;
      } else if (!solidForDigging(state) || state.method_26218(this.mc.field_1687, pos).method_1110()) {
         return HoleDigger.Cell.EMPTY;
      } else if (!this.creative() && state.method_26214(this.mc.field_1687, pos) < 0.0F) {
         return HoleDigger.Cell.UNBREAKABLE;
      } else if (this.skipContents.get() && state.method_31709()) {
         return HoleDigger.Cell.CONTENTS;
      } else if (this.avoidLava.get() && this.touches(pos, true)) {
         return HoleDigger.Cell.LAVA;
      } else if (this.avoidWater.get() && this.touches(pos, false)) {
         return HoleDigger.Cell.WATER;
      } else if (this.maxSeconds.get() > 0 && tooHard.computeIfAbsent(state, this::tooHard)) {
         return HoleDigger.Cell.TOO_HARD;
      } else if (this.broken.getOrDefault(pos, 0) >= PUT_BACK_LIMIT) {
         return HoleDigger.Cell.PUT_BACK;
      } else {
         return this.givenUp.getOrDefault(pos, HoleDigger.Cell.DIG);
      }
   }

   private boolean touches(class_2338 pos, boolean lava) {
      for (class_2350 side : class_2350.values()) {
         if (this.mc.field_1687.method_8320(pos.method_10093(side)).method_26227().method_15767(lava ? class_3486.field_15518 : class_3486.field_15517)) {
            return true;
         }
      }

      return false;
   }

   private boolean creative() {
      return this.mc.field_1724.method_68878();
   }

   private double reach() {
      return Math.min(this.range.get(), VanillaLimits.blockRange());
   }

   private boolean tooHard(class_2680 state) {
      if (this.creative()) {
         return false;
      } else {
         double best = 0.0;

         for (int slot = 0; slot <= 8; slot++) {
            if (this.usable(slot)) {
               best = Math.max(best, BlockUtils.getBreakDelta(slot, state));
            }
         }

         return best * this.maxSeconds.get() * 20.0 < 1.0;
      }
   }

   // The slots a block may be dug with. Vanilla does not mine at all with a spear in hand.
   private boolean usable(int slot) {
      return (this.autoTool.get() || slot == this.selectedSlot()) && !this.stackIn(slot).method_57826(class_9334.field_63631);
   }

   private class_1799 stackIn(int slot) {
      return this.mc.field_1724.method_31548().method_5438(slot);
   }

   private int selectedSlot() {
      return this.mc.field_1724.method_31548().method_67532();
   }

   private static int usesLeft(class_1799 stack) {
      return stack.method_7936() - stack.method_7919();
   }

   private boolean worn(class_1799 stack) {
      return this.keepDurability.get() > 0 && stack.method_7963() && usesLeft(stack) <= this.keepDurability.get();
   }

   // The hotbar slot for this block, the one in hand if it is as fast as any. WORN when the best tool is almost used up:
   // going on with the next best would dig stone by hand without saying why.
   private int slotFor(class_2680 state) {
      int selected = this.selectedSlot();
      if (this.creative()) {
         return this.usable(selected) ? selected : NONE;
      } else {
         int best = NONE;
         double bestDelta = -1.0;
         double wornDelta = -1.0;

         for (int slot = 0; slot <= 8; slot++) {
            if (this.usable(slot)) {
               double delta = BlockUtils.getBreakDelta(slot, state);
               if (this.worn(this.stackIn(slot))) {
                  wornDelta = Math.max(wornDelta, delta);
               } else if (delta > bestDelta || delta == bestDelta && slot == selected) {
                  best = slot;
                  bestDelta = delta;
               }
            }
         }

         return wornDelta > bestDelta ? WORN : best;
      }
   }

   private int percent() {
      return this.total == 0 ? 100 : Math.max(0, Math.min(99, 100 - (int)Math.ceil(100.0 * this.blocksLeft / this.total)));
   }

   private HoleDigger.Target aim(class_2338 pos) {
      LegitPlace.Result found = LegitPlace.forExistingBlock(pos, this.reach(), this.onlyInView.get() ? Stealth::allowsLook : LegitPlace.ANY_LOOK);
      return found == null ? null : new HoleDigger.Target(pos, found.side(), found.yaw(), found.pitch());
   }

   // The block of the current layer that needs the least turning. What you stand on comes last, when nothing else is left
   // of the layer: you then sink into the hole one layer at a time.
   private HoleDigger.Target pick() {
      Set<class_2338> ground = this.groundUnderMe();
      class_243 eyes = this.mc.field_1724.method_33571();
      double reachSq = this.reach() * this.reach();
      double yaw = LegitPlace.currentYaw();
      double pitch = LegitPlace.currentPitch();
      List<class_2338> near = new ArrayList<>();
      boolean onlyGround = true;

      for (class_2338 pos : this.left) {
         if (!ground.contains(pos)) {
            onlyGround = false;
            if (new class_238(pos).method_49271(eyes) <= reachSq) {
               near.add(pos);
            }
         }
      }

      if (onlyGround) {
         for (class_2338 pos : this.left) {
            if (WalkPath.dangerBelow(pos, this.maxDrop.get()) == null) {
               near.add(pos);
            }
         }
      }

      this.outOfView = false;
      near.sort(Comparator.comparingDouble(pos -> turnTo(eyes, class_243.method_24953(pos), yaw, pitch)));

      for (int i = 0; i < Math.min(TRIES_PER_TICK, near.size()); i++) {
         HoleDigger.Target found = this.aim(near.get(i));
         if (found != null) {
            return found;
         }

         if (this.onlyInView.get() && !this.outOfView) {
            this.outOfView = LegitPlace.forExistingBlock(near.get(i), this.reach()) != null;
         }
      }

      return null;
   }

   private static double turnTo(class_243 eyes, class_243 point, double yaw, double pitch) {
      double dx = point.field_1352 - eyes.field_1352;
      double dy = point.field_1351 - eyes.field_1351;
      double dz = point.field_1350 - eyes.field_1350;
      double toYaw = Math.toDegrees(Math.atan2(-dx, dz));
      double toPitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
      return Math.max(Math.abs(class_3532.method_15338(toYaw - yaw)), Math.abs(toPitch - pitch));
   }

   private Set<class_2338> groundUnderMe() {
      Set<class_2338> ground = new HashSet<>();
      if (this.mc.field_1724.method_24828()) {
         class_238 box = this.mc.field_1724.method_5829();
         int y = class_3532.method_15357(box.field_1322 - 0.05);

         for (int x = class_3532.method_15357(box.field_1323 + 1.0E-4); x <= class_3532.method_15357(box.field_1320 - 1.0E-4); x++) {
            for (int z = class_3532.method_15357(box.field_1321 + 1.0E-4); z <= class_3532.method_15357(box.field_1324 - 1.0E-4); z++) {
               ground.add(new class_2338(x, y, z));
            }
         }
      }

      return ground;
   }

   private void work() {
      class_2338 pos = this.target.pos;
      class_2680 state = this.mc.field_1687.method_8320(pos);
      if (!solidForDigging(state)) {
         this.gone();
         return;
      }

      this.targetWas = state;
      int slot = this.slotFor(state);
      if (slot == WORN) {
         int open = this.blocksLeft;
         this.stop();
         this.warning(
            "Stopped with %d blocks left: the tool for %s has %d uses or fewer left (keep-durability).",
            new Object[]{open, state.method_26204().method_9518().getString(), this.keepDurability.get()}
         );
         return;
      }

      if (slot == NONE) {
         this.letGo();
         this.stall("there is nothing in your hand or hotbar to dig with");
         return;
      }

      // The ground may have changed since the block was picked: never dig yourself into a fall.
      if (this.groundUnderMe().contains(pos) && WalkPath.dangerBelow(pos, this.maxDrop.get()) != null) {
         this.letGo();
         return;
      }

      class_3965 hit = LegitPlace.along(this.target.yaw, this.target.pitch, this.reach());
      if (hit == null || !hit.method_17777().equals(pos)) {
         HoleDigger.Target again = this.aim(pos);
         if (again == null) {
            this.letGo();
            return;
         }

         this.target = again;
      }

      // From here on the button counts as held, also in a tick that only turns or waits.
      holdsMining = true;
      if (slot != this.selectedSlot() && !HotbarSwap.select(slot) || ClickGate.slotChangedThisTick()) {
         return;
      }

      if (((InteractionManagerAccessor)this.mc.field_1761).crystal$getBlockBreakingCooldown() > 0) {
         // Vanilla's pause between two blocks runs only while the button is held; the head turns to the next one meanwhile.
         this.turn.turnTo(TURN_OWNER, this.target.yaw, this.target.pitch, TURN_PRIORITY, null);
         this.hit(pos, this.target.side);
      } else if (this.turn.turnToSettled(TURN_OWNER, this.target.yaw, this.target.pitch, TURN_PRIORITY, this.activeAction(this::mine))) {
         this.blockedTicks = 0;
         if (!solidForDigging(this.mc.field_1687.method_8320(pos))) {
            this.gone();
         }
      } else if (this.turn.lastCallBlocked() && ++this.blockedTicks > 10) {
         // Another module has the look for longer: let go of the button instead of holding it into nothing.
         this.letGo();
      }
   }

   private void mine() {
      class_3965 hit = LegitPlace.along(this.target.yaw, this.target.pitch, this.reach());
      if (hit != null && hit.method_17777().equals(this.target.pos)) {
         this.hit(hit.method_17777(), hit.method_17780());
      }
   }

   // What vanilla does every tick the attack button is held on a block.
   private void hit(class_2338 pos, class_2350 side) {
      if (this.mc.field_1761.method_2902(pos, side)) {
         this.mc.field_1687.method_74254(pos, side);
         this.mc.field_1724.method_6104(class_1268.field_5808);
      }
   }

   private void gone() {
      class_2338 pos = this.target.pos;
      this.target = null;
      this.blockedTicks = 0;
      this.rescan = true;
      this.clearTop = false;
      if (pos.method_10264() <= this.area.maxY()) {
         this.dug++;
      }

      // Sand and gravel fall into the same spot again and again, anything else that is back was put back.
      if (this.targetWas != null && !(this.targetWas.method_26204() instanceof class_2346)) {
         this.broken.merge(pos, 1, Integer::sum);
      }

      this.targetWas = null;
   }

   // Nothing of this layer can be hit from here.
   private void approach() {
      if (this.outOfView) {
         this.stall("the blocks in reach are outside your view (only-in-view), turn towards them");
      } else if (!this.autoWalk.get()) {
         this.stall(this.left.size() + " blocks of this layer cannot be hit from here, move closer");
      } else if (TurnProgress.movementKeysHeld() || this.mc.field_1690.field_1832.method_1434()) {
         // You are walking yourself.
         this.path = null;
      } else if (this.path != null) {
         this.follow();
      } else if (this.airTicks == 0 && this.ticks >= this.searchAgainAt) {
         this.searchPath();
      }
   }

   private class_2338 feet() {
      return new class_2338(
         class_3532.method_15357(this.mc.field_1724.method_23317()),
         class_3532.method_15357(this.mc.field_1724.method_23318() + 0.2),
         class_3532.method_15357(this.mc.field_1724.method_23321())
      );
   }

   private List<class_2338> nearestLeft() {
      class_243 me = this.mc.field_1724.method_33571();
      List<class_2338> nearest = new ArrayList<>(this.left);
      nearest.sort(Comparator.comparingDouble(pos -> pos.method_19770(me)));
      return nearest;
   }

   // To the nearest spot one of the blocks can be hit from. The block under your feet does not count: when it is time
   // for that one it is dug without walking anywhere.
   private void searchPath() {
      class_2338 feet = this.feet();
      List<class_2338> nearest = this.nearestLeft();
      List<class_2338> goals = nearest.subList(0, Math.min(GOALS_PER_SEARCH, nearest.size()));
      int[] rays = new int[]{RAYS_PER_SEARCH};
      // Where you stand was looked at already, from where your eyes really are.
      this.triedSpots.add(feet);
      this.path = WalkPath.find(feet, this.maxDrop.get(), spot -> !this.triedSpots.contains(spot) && this.hitsAny(spot, goals, rays));
      this.pathTicks = 0;
      this.searchAgainAt = this.ticks + 20;
      if (this.path == null) {
         if (this.area.covers(feet.method_10263(), feet.method_10260()) && feet.method_10264() <= this.layer + 2) {
            // No way to any of them from inside the hole: what is left standing shuts them in.
            for (class_2338 pos : goals) {
               this.giveUp(pos);
            }

            this.triedSpots.clear();
            this.rescan = true;
         } else {
            this.triedSpots.clear();
            this.searchAgainAt = this.ticks + 100;
            this.stallTicks = 1000;
            this.stall("no safe way leads to the next block from here, walk closer yourself");
         }
      }
   }

   private void giveUp(class_2338 pos) {
      boolean drop = this.groundUnderMe().contains(pos) && WalkPath.dangerBelow(pos, this.maxDrop.get()) != null;
      this.givenUp.put(pos, drop ? HoleDigger.Cell.DROP : HoleDigger.Cell.UNREACHABLE);
   }

   private boolean hitsAny(class_2338 spot, List<class_2338> goals, int[] rays) {
      class_243 eyes = new class_243(spot.method_10263() + 0.5, spot.method_10264() + this.mc.field_1724.method_5751(), spot.method_10260() + 0.5);
      // A little closer than need be: you never stop exactly on the middle of a block.
      double reach = this.reach() - 0.3;

      for (class_2338 pos : goals) {
         if (!pos.equals(spot.method_10074()) && new class_238(pos).method_49271(eyes) <= reach * reach) {
            for (class_2350 side : class_2350.values()) {
               class_243 face = class_243.method_24953(pos).method_1031(side.method_10148() * 0.5, side.method_10164() * 0.5, side.method_10165() * 0.5);
               double facing = (eyes.field_1352 - face.field_1352) * side.method_10148()
                  + (eyes.field_1351 - face.field_1351) * side.method_10164()
                  + (eyes.field_1350 - face.field_1350) * side.method_10165();
               if (facing > 0.0 && WalkPath.top(pos.method_10093(side)) < 1.0 && rays[0]-- > 0 && this.sees(eyes, face, pos)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private boolean sees(class_243 eyes, class_243 face, class_2338 pos) {
      class_243 beyond = face.method_1019(face.method_1020(eyes).method_1029().method_1021(0.6));
      class_3965 hit = this.mc
         .field_1687
         .method_17742(new class_3959(eyes, beyond, class_3960.field_17559, class_242.field_1348, this.mc.field_1724));
      return hit != null && hit.method_17783() == class_240.field_1332 && hit.method_17777().equals(pos);
   }

   private double besides(class_2338 spot) {
      return Math.hypot(spot.method_10263() + 0.5 - this.mc.field_1724.method_23317(), spot.method_10260() + 0.5 - this.mc.field_1724.method_23321());
   }

   private void follow() {
      class_2338 feet = this.feet();

      while (!this.path.isEmpty() && feet.equals(this.path.get(0)) && this.besides(feet) < 0.3) {
         this.path.remove(0);
         this.pathTicks = 0;
      }

      this.pathTicks++;
      if (this.path.isEmpty()) {
         if (this.pathTicks > 5) {
            // On the spot and still nothing to hit: on to the next one.
            this.path = null;
            this.searchAgainAt = this.ticks;
         }
      } else if (this.pathTicks > 40) {
         // Pushed off the way, or something stands in it by now.
         this.path = null;
      } else {
         class_2338 next = this.path.get(0);
         boolean swim = this.mc.field_1724.method_5799() && next.method_10264() >= feet.method_10264();
         AutoWalk.hold(
            next.method_10263() + 0.5 - this.mc.field_1724.method_23317(),
            next.method_10260() + 0.5 - this.mc.field_1724.method_23321(),
            this.mc.field_1724.method_36454(),
            next.method_10264() > feet.method_10264() || swim
         );
      }
   }

   private void stall(String reason) {
      if (++this.stallTicks >= 40 && !reason.equals(this.stallReason)) {
         this.stallReason = reason;
         this.warning("Not digging: %s.", new Object[]{reason});
      }
   }

   private void finish() {
      int count = this.dug;
      List<String> standing = new ArrayList<>();

      for (Map.Entry<HoleDigger.Cell, Integer> entry : this.kept.entrySet()) {
         standing.add(entry.getValue() + " " + entry.getKey().label);
      }

      Set<class_2338> marks = this.keptBlocks;
      this.stop();
      this.unmark();
      this.keptBlocks = marks;
      this.info("Hole finished, %d blocks dug.%s", new Object[]{count, standing.isEmpty() ? "" : " Left standing: " + String.join(", ", standing) + "."});
   }

   @EventHandler
   private void onRender(Render3DEvent event) {
      if (this.mc.field_1687 != null) {
         if (this.shown != null && this.markedWorld == this.mc.field_1687) {
            this.renderArea(event, this.shown);
         }

         class_2338 block = this.target != null ? this.target.pos : this.hover;
         if (block != null) {
            event.renderer.box(block, this.blockColor.get(), this.blockColor.get(), ShapeMode.Both, 0);
         }

         for (class_2338 pos : this.keptBlocks) {
            event.renderer.box(pos, this.keptColor.get(), this.keptColor.get(), ShapeMode.Both, 0);
         }
      }
   }

   private void renderArea(Render3DEvent event, DigArea hole) {
      Color side = this.sideColor.get();
      Color line = this.lineColor.get();
      if (!hole.round()) {
         event.renderer
            .box(hole.minX(), hole.minY(), hole.minZ(), hole.maxX() + 1, hole.maxY() + 1, hole.maxZ() + 1, side, line, ShapeMode.Both, 0);
      } else {
         for (int[] edge : this.shownOutline) {
            event.renderer.sideVertical(edge[0], hole.minY(), edge[1], edge[2], hole.maxY() + 1, edge[3], side, line, ShapeMode.Both);
         }
      }
   }

   @EventHandler
   private void onRender2D(Render2DEvent event) {
      if (this.showText.get() && !this.mc.field_1690.field_1842 && this.mc.field_1755 == null && this.mc.field_1724 != null) {
         String size = null;
         String hint;
         if (this.digging) {
            hint = this.percent() + "%, " + this.blocksLeft + " blocks left" + (this.pauseReason == null ? "" : ", paused: " + this.pauseReason);
         } else if (this.shown == null) {
            hint = this.selectBind.get() + ": first corner";
         } else {
            size = this.shown.size() + " (" + this.shownColumns * this.shown.sizeY() + " blocks)";
            hint = this.second == null ? this.selectBind.get() + ": corner across" : this.digBind.get() + ": dig";
         }

         TextRenderer text = TextRenderer.get();
         text.begin(1.0, false, true);
         double y = Utils.getWindowHeight() / 2.0 + CROSSHAIR_GAP * this.mc.method_22683().method_4495();
         if (size != null) {
            this.centered(size, y);
            y += text.getHeight(true);
         }

         this.centered(hint, y);
         text.end();
      }
   }

   private void centered(String line, double y) {
      TextRenderer text = TextRenderer.get();
      text.render(line, (Utils.getWindowWidth() - text.getWidth(line, true)) / 2.0, y, this.lineColor.get(), true);
   }

   public String getInfoString() {
      if (!this.digging) {
         return this.second != null ? "ready" : null;
      } else {
         return this.pauseReason != null ? "paused: " + this.pauseReason : this.percent() + "%, " + this.blocksLeft + " left";
      }
   }

   public static enum Shape {
      Box,
      Round;
   }

   // What a spot of the hole is to the digger. The ones with a label are blocks it leaves standing.
   private static enum Cell {
      EMPTY(null),
      DIG(null),
      UNBREAKABLE("unbreakable"),
      CONTENTS("with contents"),
      LAVA("next to lava"),
      WATER("next to water"),
      TOO_HARD("too hard for your tools"),
      PUT_BACK("put back by the server"),
      DROP("under your feet, above a deep drop or something that hurts"),
      UNREACHABLE("out of reach");

      final String label;

      private Cell(String label) {
         this.label = label;
      }
   }

   private record Target(class_2338 pos, class_2350 side, double yaw, double pitch) {
   }
}
