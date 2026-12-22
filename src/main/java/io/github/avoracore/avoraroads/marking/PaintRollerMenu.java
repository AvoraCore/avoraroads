// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.marking;

import io.github.avoracore.avoraroads.WideButton;
import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/** Picks what the held paint roller paints. Button ids: every pattern in enum order, then every colour. */
public class PaintRollerMenu extends AbstractContainerMenu {
    private static final int PATTERNS = Marking.Pattern.values().length;
    private static final int COLORS = Marking.Color.values().length;

    private final InteractionHand hand;
    /** 0 pattern, 1 colour (ordinals). */
    private final ContainerData data;
    private final WideButton wide = new WideButton();

    /** Client side. */
    public PaintRollerMenu(int id) {
        this(id, InteractionHand.MAIN_HAND, new SimpleContainerData(2));
    }

    public PaintRollerMenu(int id, Player player, InteractionHand hand) {
        this(id, hand, new ContainerData() {
            @Override
            public int get(int index) {
                Marking.RollerSettings s = PaintRollerItem.settings(player.getItemInHand(hand));
                return index == 0 ? s.pattern().ordinal() : s.color().ordinal();
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 2;
            }
        });
    }

    private PaintRollerMenu(int id, InteractionHand hand, ContainerData data) {
        super(ModRegistry.PAINT_ROLLER_MENU.get(), id);
        this.hand = hand;
        this.data = data;
        addDataSlots(data);
    }

    public static int button(Marking.Pattern pattern) {
        return pattern.ordinal();
    }

    public static int button(Marking.Color color) {
        return PATTERNS + color.ordinal();
    }

    public Marking.Pattern pattern() {
        return Marking.Pattern.values()[data.get(0)];
    }

    public Marking.Color color() {
        return Marking.Color.values()[data.get(1)];
    }

    @Override
    public boolean clickMenuButton(Player player, int sentId) {
        int buttonId = wide.receive(sentId);
        ItemStack roller = player.getItemInHand(hand);
        if (buttonId < 0 || buttonId >= PATTERNS + COLORS || !roller.is(ModRegistry.PAINT_ROLLER.get())) {
            return false;
        }
        Marking.RollerSettings s = PaintRollerItem.settings(roller);
        ModRegistry.ROLLER_SETTINGS.set(roller, buttonId < PATTERNS
                ? new Marking.RollerSettings(Marking.Pattern.values()[buttonId], s.color())
                : new Marking.RollerSettings(s.pattern(), Marking.Color.values()[buttonId - PATTERNS]));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.getItemInHand(hand).is(ModRegistry.PAINT_ROLLER.get());
    }
}
