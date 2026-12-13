package kaptainwutax.seedcrackerX.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Opens the SeedCracker screen with a key (default K, rebindable in Controls), so no chat command is needed. */
public final class SeedGui {
    private SeedGui() {}

    private static KeyMapping open;

    public static void init() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("seedcrackerx", "main"));
        open = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.seedcrackerx.open", InputConstants.KEY_K, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new SeedScreen());
            }
        });
    }
}
