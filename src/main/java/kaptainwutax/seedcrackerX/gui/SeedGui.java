package kaptainwutax.seedcrackerX.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Opens the SeedCracker screen with a key (default K, rebindable in Controls), so no chat command is needed. */
public final class SeedGui {
    private SeedGui() {}

    private static KeyMapping open;

    public static void init() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("seedcrackerx", "main"));
        open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.seedcrackerx.open", InputConstants.KEY_K, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) {
                if (mc.gui.screen() == null) mc.gui.setScreen(new SeedScreen());
            }
        });
    }
}
