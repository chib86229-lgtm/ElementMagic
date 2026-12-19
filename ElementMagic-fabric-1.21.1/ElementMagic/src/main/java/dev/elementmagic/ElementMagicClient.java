package dev.elementmagic;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ElementMagicClient implements ClientModInitializer {
    private static final KeyBinding[] KEYS = new KeyBinding[5];

    @Override
    public void onInitializeClient() {
        // Z X C V B = chiêu 1..5 (đổi được trong Options > Controls)
        int[] codes = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B};
        for (int i = 0; i < 5; i++) {
            KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.elementmagic.skill" + (i + 1), InputUtil.Type.KEYSYM, codes[i],
                    "key.categories.elementmagic"));
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            for (int i = 0; i < 5; i++) {
                while (KEYS[i].wasPressed()) {
                    ClientPlayNetworking.send(new CastPayload(i));
                }
            }
        });
    }
}
