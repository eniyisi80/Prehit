package com.example.fisekkilic;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

public class FisekKilicMod implements ClientModInitializer {

    private static final int MIN_WAIT = 2;
    private static final int EXTRA_TICKS = 2;
    private static final int MAX_WAIT = 60;

    private static boolean enabled = false;
    private static boolean performing = false;
    private static int returnSlot = -1;
    private static Entity pendingTarget = null;
    private static int elapsed = 0;
    private static boolean ready = false;
    private static int extra = 0;

    @Override
    public void onInitializeClient() {

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("ping=aç").executes(ctx -> {
                enabled = true;
                ctx.getSource().sendFeedback(Text.literal("§aFişek-Kılıç modu AÇIK"));
                return 1;
            }));
            dispatcher.register(ClientCommandManager.literal("ms=kapa").executes(ctx -> {
                enabled = false;
                reset();
                ctx.getSource().sendFeedback(Text.literal("§cFişek-Kılıç modu KAPALI"));
                return 1;
            }));
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient || performing) return ActionResult.PASS;
            if (pendingTarget != null) return ActionResult.FAIL;
            if (!enabled || !player.isFallFlying()) return ActionResult.PASS;

            PlayerInventory inv = player.getInventory();
            if (!inv.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) return ActionResult.PASS;

            int swordSlot = findBestSword(inv);
            if (swordSlot == -1) return ActionResult.PASS;

            returnSlot = inv.selectedSlot;
            inv.selectedSlot = swordSlot;
            pendingTarget = entity;
            elapsed = 0;
            ready = false;
            extra = EXTRA_TICKS;
            return ActionResult.FAIL;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pendingTarget == null) return;
            if (client.player == null || client.interactionManager == null) {
                reset();
                return;
            }
            elapsed++;

            if (!ready) {
                boolean charged = elapsed >= MIN_WAIT
                        && client.player.getAttackCooldownProgress(0.0f) >= 1.0f;
                if (charged) {
                    ready = true;
                } else if (elapsed < MAX_WAIT) {
                    return;
                }
            }
            if (--extra > 0) return;

            Entity target = pendingTarget;
            if (target.isAlive() && client.player.squaredDistanceTo(target) < 36.0) {
                performing = true;
                try {
                    client.interactionManager.attackEntity(client.player, target);
                    client.player.swingHand(Hand.MAIN_HAND);
                } finally {
                    performing = false;
                }
            }
            client.player.getInventory().selectedSlot = returnSlot;
            reset();
        });
    }

    private static void reset() {
        pendingTarget = null;
        returnSlot = -1;
        elapsed = 0;
        ready = false;
        extra = 0;
    }

    private static int findBestSword(PlayerInventory inv) {
        int best = -1;
        int bestScore = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isIn(ItemTags.SWORDS)) continue;
            int score = score(s);
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    private static int score(ItemStack s) {
        if (s.isOf(Items.NETHERITE_SWORD)) return 5;
        if (s.isOf(Items.DIAMOND_SWORD)) return 4;
        if (s.isOf(Items.IRON_SWORD)) return 3;
        if (s.isOf(Items.STONE_SWORD)) return 2;
        return 1;
    }
}
