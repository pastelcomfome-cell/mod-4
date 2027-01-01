package br.celular;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class CelularMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category categoria = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("celular", "geral"));
        KeyMapping abrir = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Abrir celular", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, categoria));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (abrir.consumeClick()) {
                if (client.screen == null) client.setScreen(new TelaCelular());
            }
        });
    }
}
