package by.timeslowly.ds_ssc_compatibility;

import by.timeslowly.ds_ssc_compatibility.config.CompatibilityConfig;
import by.timeslowly.ds_ssc_compatibility.client.ClientCompat;
import by.timeslowly.ds_ssc_compatibility.attachment.CompatibilityAttachments;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(DS_SSC_Compatibility.MODID)
public class DS_SSC_Compatibility {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "ds_ssc_compatibility";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    public DS_SSC_Compatibility(IEventBus modEventBus, ModContainer modContainer) {
        CompatibilityAttachments.REGISTRY.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SERVER, CompatibilityConfig.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientCompat.registerConfigScreen(modContainer);
        }
    }

}
