package com.jason.npcs;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Mochila do NPC (27) + equipamentos (6: mão, escudo, cabeça, peito, pernas, pés). */
public class MenuEquip extends AbstractContainerMenu {
    public MenuEquip(int id, Inventory invJogador, FriendlyByteBuf buf) {
        this(id, invJogador, new SimpleContainer(27), new SimpleContainer(6));
    }

    public MenuEquip(int id, Inventory invJogador, Container mochila, Container equipamentos) {
        super(NpcsMod.MENU_EQUIP.get(), id);
        checkContainerSize(mochila, 27);
        checkContainerSize(equipamentos, 6);
        mochila.startOpen(invJogador.player);
        // mochila 3x9
        for (int linha = 0; linha < 3; linha++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(mochila, col + linha * 9, 8 + col * 18, 18 + linha * 18));
        // equipamentos em coluna à direita
        for (int i = 0; i < 6; i++)
            addSlot(new Slot(equipamentos, i, 176, 18 + i * 18));
        // inventário do jogador
        for (int linha = 0; linha < 3; linha++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(invJogador, col + linha * 9 + 9, 8 + col * 18, 140 + linha * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(invJogador, col, 8 + col * 18, 198));
    }

    @Override public ItemStack quickMoveStack(Player jogador, int indice) {
        ItemStack resultado = ItemStack.EMPTY;
        Slot slot = slots.get(indice);
        if (slot != null && slot.hasItem()) {
            ItemStack pilha = slot.getItem();
            resultado = pilha.copy();
            if (indice < 33) {
                if (!moveItemStackTo(pilha, 33, 69, true)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(pilha, 0, 33, false)) return ItemStack.EMPTY;
            if (pilha.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        }
        return resultado;
    }

    @Override public boolean stillValid(Player jogador) { return true; }
}
