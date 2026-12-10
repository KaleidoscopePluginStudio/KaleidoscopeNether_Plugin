package ict.minesunshineone.nether.bootstrap;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import net.kaleidoscope.lib.plugin.SourceDataBootstrap;

/** Local Paper PluginBootstrap so createPlugin() resolves KaleidoscopeNetherPlugin from Nether's classloader. */
public final class NetherBootstrap implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        SourceDataBootstrap.register(context, "enchantment-data.zip", "enchantments");
    }
}
