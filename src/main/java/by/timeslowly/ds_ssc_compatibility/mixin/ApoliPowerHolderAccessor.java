package by.timeslowly.ds_ssc_compatibility.mixin;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Raw bookkeeping view. Gameplay code must use the filtered PowerHolderComponent methods instead. */
@Mixin(targets = "io.github.apace100.apoli.component.PowerHolderComponentImpl", remap = false)
public interface ApoliPowerHolderAccessor {
    @Accessor("powers")
    ConcurrentHashMap<Object, Object> dssc$getRawPowers();

    @Accessor("powerSources")
    ConcurrentHashMap<Object, List<ResourceLocation>> dssc$getRawSources();
}
