package com.jason.npcs;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.Optional;

/** Igual inventário de player: armadura à esquerda, escudo, crafting 2x2, mochila do NPC e inventário. */
public class MenuEquip extends AbstractContainerMenu {
    private final CraftingContainer crafting = new TransientCraftingContainer(this, 2, 2);
    private final ResultContainer resultado = new ResultContainer();
    private final Player jogador;

    public MenuEquip(int id, Inventory invJogador, FriendlyByteBuf buf) {
        this(id, invJogador, new SimpleContainer(27), new SimpleContainer(6));
    }

    public MenuEquip(int id, Inventory invJogador, Container mochila, Container equipamentos) {
        super(NpcsMod.MENU_EQUIP.get(), id);
        this.jogador = invJogador.player;
        checkContainerSize(mochila, 27);
        checkContainerSize(equipamentos, 6);
        // equipamentos: 0 mão, 1 escudo, 2 cabeça, 3 peito, 4 pernas, 5 pés
        addSlot(new Slot(equipamentos, 2, 8, 18));   // cabeça
        addSlot(new Slot(equipamentos, 3, 8, 36));   // peito
        addSlot(new Slot(equipamentos, 4, 8, 54));   // pernas
        addSlot(new Slot(equipamentos, 5, 8, 72));   // pés
        addSlot(new Slot(equipamentos, 1, 62, 90));  // escudo
        addSlot(new Slot(equipamentos, 0, 44, 90));  // mão
        // crafting 2x2 + resultado
        for (int linha = 0; linha < 2; linha++)
            for (int col = 0; col < 2; col++)
                addSlot(new Slot(crafting, col + linha * 2, 116 + col * 18, 27 + linha * 18));
        addSlot(new ResultSlot(invJogador.player, crafting, resultado, 0, 170, 36));
        // mochila do NPC 3x9
        for (int linha = 0; linha < 3; linha++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(mochila, col + linha * 9, 8 + col * 18, 116 + linha * 18));
        // inventário do jogador
        for (int linha = 0; linha < 3; linha++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(invJogador, col + linha * 9 + 9, 8 + col * 18, 178 + linha * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(invJogador, col, 8 + col * 18, 236));
    }

    @Override public void slotsChanged(Container container) {
        if (jogador instanceof ServerPlayer p) {
            Optional<CraftingRecipe> receita = p.server.getRecipeManager()
                    .getRecipeFor(RecipeType.CRAFTING, crafting, p.level());
            resultado.setItem(0, receita.map(r -> r.assemble(crafting, p.level().registryAccess()))
                    .orElse(ItemStack.EMPTY));
        }
        super.slotsChanged(container);
    }

    @Override public void removed(Player jogador) {
        super.removed(jogador);
        if (!jogador.level().isClientSide) clearContainer(jogador, crafting);
    }

    @Override public ItemStack quickMoveStack(Player jogador, int indice) {
        ItemStack resultadoPilha = ItemStack.EMPTY;
        Slot slot = slots.get(indice);
        if (slot != null && slot.hasItem()) {
            ItemStack pilha = slot.getItem();
            resultadoPilha = pilha.copy();
            if (indice < 38) {
                if (!moveItemStackTo(pilha, 38, 74, true)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(pilha, 11, 38, false)) return ItemStack.EMPTY;
            if (pilha.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        }
        return resultadoPilha;
    }

    @Override public boolean stillValid(Player jogador) { return true; }
}
