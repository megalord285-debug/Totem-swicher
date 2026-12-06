package com.example.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.ThreadLocalRandom;

public class AutoTotem implements ClientModInitializer {

    private static final int CHECK_INTERVAL = 20; // ticks (1 second)

    private enum State { IDLE, OPENED, SWAPPED }

    private static boolean enabled = false;
    private static KeyMapping toggleKey;

    private State state = State.IDLE;
    private int timer = 0;
    private int wait = 0;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.autototem.toggle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_T,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                onTick(mc);
            } catch (Throwable ignored) {
                // never crash the game
            }
        });
    }

    private void onTick(Minecraft mc) {
        while (toggleKey.consumeClick()) {
            enabled = !enabled; // silent toggle
            reset();
            // T is also the vanilla chat key: close the chat if it just opened
            if (mc.screen instanceof ChatScreen) {
                mc.setScreen(null);
            }
        }

        Player player = mc.player;
        if (!enabled || player == null || mc.level == null || mc.gameMode == null) {
            reset();
            return;
        }

        switch (state) {
            case IDLE -> {
                if (mc.screen != null) return; // don't interfere with other screens
                if (++timer < CHECK_INTERVAL) return;
                timer = 0;

                if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
                if (findTotemSlot(player) == -1) return;

                mc.setScreen(new InventoryScreen(player)); // really opens the inventory
                state = State.OPENED;
                wait = randomDelay();
            }
            case OPENED -> {
                if (!(mc.screen instanceof InventoryScreen)) {
                    reset();
                    return;
                }
                if (--wait > 0) return;

                int slot = findTotemSlot(player);
                if (slot == -1) {
                    mc.screen.onClose();
                    reset();
                    return;
                }

                // swap the totem with the offhand (button 40 = offhand)
                mc.gameMode.handleInventoryMouseClick(
                        player.inventoryMenu.containerId, slot, 40, ClickType.SWAP, player);
                state = State.SWAPPED;
                wait = randomDelay();
            }
            case SWAPPED -> {
                if (--wait > 0) return;
                if (mc.screen instanceof InventoryScreen) {
                    mc.screen.onClose(); // closes the inventory
                }
                reset();
            }
        }
    }

    // inventory menu slots: 9-35 main inventory, 36-44 hotbar
    private static int findTotemSlot(Player player) {
        for (int i = 9; i <= 44; i++) {
            Slot s = player.inventoryMenu.slots.get(i);
            if (s.getItem().is(Items.TOTEM_OF_UNDYING)) return i;
        }
        return -1;
    }

    private static int randomDelay() {
        return ThreadLocalRandom.current().nextInt(3, 8);
    }

    private void reset() {
        state = State.IDLE;
        timer = 0;
        wait = 0;
    }
					}
