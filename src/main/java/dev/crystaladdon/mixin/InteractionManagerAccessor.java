package dev.crystaladdon.mixin;

import net.minecraft.class_636;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({class_636.class})
public interface InteractionManagerAccessor {
   @Accessor("field_3716")
   int crystal$getBlockBreakingCooldown();
}
