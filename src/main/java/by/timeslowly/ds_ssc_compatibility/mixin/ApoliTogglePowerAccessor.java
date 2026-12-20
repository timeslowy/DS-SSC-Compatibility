package by.timeslowly.ds_ssc_compatibility.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Turns a persisted toggle off without replaying its onUse action when SSC is suspended. */
@Mixin(targets = "io.github.apace100.apoli.power.TogglePower", remap = false)
public interface ApoliTogglePowerAccessor {
    @Accessor("isActive")
    void dssc$setToggleActive(boolean active);
}
