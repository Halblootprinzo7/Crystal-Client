package dev.crystaladdon.modules;

import dev.crystaladdon.CrystalAddon;
import dev.crystaladdon.CrystalModule;
import java.util.HashMap;
import java.util.Map;
import meteordevelopment.meteorclient.events.entity.player.BreakBlockEvent;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.render.Render2DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent.Post;
import meteordevelopment.meteorclient.renderer.text.TextRenderer;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.BoolSetting.Builder;
import meteordevelopment.meteorclient.systems.modules.render.Xray;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.class_2338;
import net.minecraft.class_239;
import net.minecraft.class_2680;
import net.minecraft.class_3965;

public class OreSpeed extends CrystalModule {
   private static final int RATE_TICKS = 1200;
   // In GUI pixels: clear of the crosshair and the attack indicator under it.
   private static final int CROSSHAIR_GAP = 16;
   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final SettingGroup sgRender = this.settings.createGroup("Render");
   private final Setting<Boolean> onlyOres = this.sgGeneral
      .add(
         ((Builder)((Builder)((Builder)new Builder().name("only-ores")).description("Show the time for ores only. Off shows it for every block you look at."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> showRate = this.sgGeneral
      .add(
         ((Builder)((Builder)((Builder)new Builder().name("show-rate"))
                  .description("Also show how many ores you mined in the last minute and in total since you joined or turned this on."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Double> scale = this.sgRender
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("scale"))
               .description("Size of the text under the crosshair."))
            .defaultValue(1.0)
            .min(0.5)
            .sliderRange(0.5, 3.0)
            .build()
      );
   private final Setting<SettingColor> color = this.sgRender
      .add(
         ((meteordevelopment.meteorclient.settings.ColorSetting.Builder)((meteordevelopment.meteorclient.settings.ColorSetting.Builder)new meteordevelopment.meteorclient.settings.ColorSetting.Builder()
                  .name("color"))
               .description("Colour of the text."))
            .defaultValue(new SettingColor(160, 60, 255))
            .build()
      );
   private final Setting<SettingColor> noDropColor = this.sgRender
      .add(
         ((meteordevelopment.meteorclient.settings.ColorSetting.Builder)((meteordevelopment.meteorclient.settings.ColorSetting.Builder)new meteordevelopment.meteorclient.settings.ColorSetting.Builder()
                  .name("no-drop-color"))
               .description("Colour when the block would drop nothing with the item in your hand."))
            .defaultValue(new SettingColor(255, 60, 60))
            .build()
      );
   // Ores broken in the last minute and when. Keyed by position, so an ore the server put back counts once when it is
   // mined again.
   private final Map<class_2338, Long> mined = new HashMap<>();
   private int total;
   private long tick;
   private String timeLine;
   private String shortTime;
   private boolean drops;
   private long clearedForVersion = -1L;

   public OreSpeed() {
      super(CrystalAddon.CATEGORY, "ore-speed", "Shows how long the ore you look at takes to mine with the item in your hand, and how many ores you mine a minute.");
   }

   public void onActivate() {
      if (this.activationVersion() != this.clearedForVersion) {
         this.clearedForVersion = this.activationVersion();
         this.reset();
      }
   }

   private void reset() {
      this.mined.clear();
      this.total = 0;
      this.timeLine = null;
      this.shortTime = null;
   }

   @EventHandler
   private void onGameLeft(GameLeftEvent event) {
      this.reset();
   }

   // Ahead of the modules that cancel this event: with No Ghost Blocks on the block still breaks, only later.
   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   private void onBreakBlock(BreakBlockEvent event) {
      if (this.mc.field_1687 != null && isOre(this.mc.field_1687.method_8320(event.blockPos))) {
         if (this.mined.put(event.blockPos.method_10062(), this.tick) == null) {
            this.total++;
         }
      }
   }

   @EventHandler
   private void onTick(Post event) {
      this.tick++;
      this.mined.values().removeIf(at -> this.tick - at >= RATE_TICKS);
      this.timeLine = null;
      this.shortTime = null;
      if (this.mc.field_1724 != null && this.mc.field_1687 != null) {
         if (this.mc.field_1765 instanceof class_3965 hit && hit.method_17783() == class_239.class_240.field_1332) {
            class_2680 state = this.mc.field_1687.method_8320(hit.method_17777());
            if (!state.method_26215() && (!(Boolean)this.onlyOres.get() || isOre(state))) {
               this.read(state, hit.method_17777());
            }
         }
      }
   }

   private void read(class_2680 state, class_2338 pos) {
      this.drops = this.mc.field_1724.method_68878() || this.mc.field_1724.method_7305(state);
      int ticks = this.mc.field_1724.method_68878() ? 0 : BreakTime.ticks(state.method_26165(this.mc.field_1724, this.mc.field_1687, pos));
      this.shortTime = BreakTime.label(ticks);
      this.timeLine = state.method_26204().method_9518().getString()
         + ": "
         + this.shortTime
         + (ticks > 0 ? " (" + ticks + " ticks)" : "")
         + (this.drops ? "" : ", no drop");
   }

   private static boolean isOre(class_2680 state) {
      return Xray.ORES.contains(state.method_26204());
   }

   private String rateLine() {
      return (Boolean)this.showRate.get() && !this.mined.isEmpty() ? this.mined.size() + " ores/min, " + this.total + " total" : null;
   }

   @EventHandler
   private void onRender2D(Render2DEvent event) {
      String rate = this.rateLine();
      if (!this.mc.field_1690.field_1842 && (this.timeLine != null || rate != null)) {
         TextRenderer text = TextRenderer.get();
         text.begin((Double)this.scale.get(), false, true);
         // The event's own size is in GUI pixels, what is drawn here is not.
         double y = Utils.getWindowHeight() / 2.0 + CROSSHAIR_GAP * this.mc.method_22683().method_4495();
         if (this.timeLine != null) {
            this.centered(this.timeLine, y, this.drops ? (Color)this.color.get() : (Color)this.noDropColor.get());
            y += text.getHeight(true);
         }

         if (rate != null) {
            this.centered(rate, y, (Color)this.color.get());
         }

         text.end();
      }
   }

   private void centered(String line, double y, Color color) {
      TextRenderer text = TextRenderer.get();
      text.render(line, (Utils.getWindowWidth() - text.getWidth(line, true)) / 2.0, y, color, true);
   }

   public String getInfoString() {
      return this.shortTime != null ? this.shortTime : (this.mined.isEmpty() ? null : this.mined.size() + "/min");
   }

   static final class BreakTime {
      private static final int NEVER = -1;

      private BreakTime() {
      }

      // Vanilla adds delta to the break progress once a tick and breaks the block when it reaches 1. Added up the same
      // way, float rounding included. 0 is a block that breaks on the click, NEVER one that does not break at all.
      static int ticks(float delta) {
         if (delta >= 1.0F) {
            return 0;
         } else if (!(delta > 0.0F)) {
            return NEVER;
         } else if (delta < 1.0E-4F) {
            // Minutes long; a rounded tick no longer matters, adding up millions of them every tick would.
            return (int)Math.ceil(1.0 / delta);
         } else {
            float progress = 0.0F;
            int ticks = 0;

            while (progress < 1.0F) {
               progress += delta;
               ticks++;
            }

            return ticks;
         }
      }

      static String label(int ticks) {
         if (ticks == NEVER) {
            return "unbreakable";
         } else {
            return ticks == 0 ? "instant" : String.format("%.2fs", ticks / 20.0);
         }
      }
   }
}
