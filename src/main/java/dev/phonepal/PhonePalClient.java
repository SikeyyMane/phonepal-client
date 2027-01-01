package dev.phonepal;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;

public final class PhonePalClient implements ClientModInitializer {
    static SocialConnection social;
    private boolean wasPressed;
    @Override public void onInitializeClient() {
        social = new SocialConnection();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("phonepal","notifications"),
            (graphics,ticks) -> { if (net.minecraft.client.Minecraft.getInstance().screen == null) Notifications.render(graphics); });
        ScreenEvents.AFTER_INIT.register((client,screen,width,height) -> {
            ScreenEvents.afterRender(screen).register((sc,g,mx,my,delta) -> Notifications.render(g));
            if (screen instanceof TitleScreen || screen instanceof PauseScreen || screen instanceof JoinMultiplayerScreen)
                Screens.getButtons(screen).add(Button.builder(Component.literal("PhonePal"), b ->
                    client.setScreen(new PhoneScreen(screen))).bounds(8,8,90,20).build());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            social.tick(client);
            boolean pressed=GLFW.glfwGetKey(client.getWindow().handle(),GLFW.GLFW_KEY_O)==GLFW.GLFW_PRESS;
            if (pressed && !wasPressed && client.screen==null && client.level!=null)
                client.setScreen(new PhoneScreen(null));
            wasPressed=pressed;
        });
    }
}
