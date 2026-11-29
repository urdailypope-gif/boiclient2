package com.boi.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class BoiClient implements ClientModInitializer {
    public static State state;

    @Override public void onInitializeClient() {
        state = State.load();
        Spotify.start(state);

        KeyBinding menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.boiclient.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
            KeyBinding.Category.create(Identifier.of("boiclient", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.wasPressed()) mc.setScreen(new MenuScreen(state));
        });

        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (overlay) return;
            String line = msg.getString();
            if (!Auction.handle(state, line) && state.debug && line.contains("$")) say("[unmatched] " + line);
        });

        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT,
            Identifier.of("boiclient", "hud"), (ctx, tick) -> Hud.render(ctx, state));

        ClientCommandRegistrationCallback.EVENT.register((d, r) -> d.register(
            ClientCommandManager.literal("boi")
                .then(ClientCommandManager.literal("reset").executes(c -> {
                    state.sales = state.spent = 0; state.sold = state.bought = 0; state.txs.clear(); state.save();
                    say("Stats reset."); return 1; }))
                .then(ClientCommandManager.literal("debug").executes(c -> {
                    state.debug = !state.debug; state.save();
                    say("Debug " + (state.debug ? "ON" : "OFF")); return 1; }))
                .then(ClientCommandManager.literal("spotify")
                    .then(ClientCommandManager.literal("id").then(ClientCommandManager.argument("clientId", StringArgumentType.word()).executes(c -> {
                        state.spotifyClientId = StringArgumentType.getString(c, "clientId"); state.save();
                        say("Spotify client ID saved. Now type /boi spotify login"); return 1; })))
                    .then(ClientCommandManager.literal("login").executes(c -> {
                        try { Spotify.login(state); say("Opening Spotify login in your browser..."); }
                        catch (Exception e) { say(e.getMessage()); }
                        return 1; }))
                    .then(ClientCommandManager.literal("logout").executes(c -> { Spotify.logout(state); say("Spotify disconnected."); return 1; }))
                    .executes(c -> { say("Spotify: " + Spotify.status); return 1; }))
                .executes(c -> { say("Right Shift opens the menu. /boi spotify, /boi debug, /boi reset"); return 1; })));
    }

    static void say(String s) {
        var p = MinecraftClient.getInstance().player;
        if (p != null) p.sendMessage(Text.literal("[Boi] " + s), false);
    }
}
