package com.jason.npcs.client;

import com.jason.npcs.Npc;
import com.jason.npcs.NpcsMod;
import com.jason.npcs.Rede;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.entity.player.Inventory;
import com.jason.npcs.MenuEquip;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Cliente {
    private static final Map<Integer, List<String>> HISTORICO = new HashMap<>();
    private static Rede.Abrir atual;
    // seleção de área para plantar/construir
    private static String selTipo, selDetalhe;
    private static int selNpc = -1;
    private static BlockPos selPrimeiro;

    public static void abrirMenu(Rede.Abrir m) {
        atual = m;
        Minecraft.getInstance().setScreen(new MenuNpc());
    }

    public static void resposta(Rede.Resposta m) {
        HISTORICO.computeIfAbsent(m.id(), k -> new ArrayList<>()).add(m.nome() + ": " + m.texto());
        if (atual != null && atual.id() == m.id())
            atual = new Rede.Abrir(atual.id(), atual.nome(), atual.genero(), atual.personalidade(),
                    m.confianca(), atual.divida(), atual.idade(), atual.estadoCivil());
    }

    @Mod.EventBusSubscriber(modid = NpcsMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Registro {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(NpcsMod.NPC.get(), DesenhoNpc::new);
        }

        @SubscribeEvent
        public static void menus(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
            e.enqueueWork(() -> MenuScreens.register(NpcsMod.MENU_EQUIP.get(), TelaInventario::new));
        }
    }

    @Mod.EventBusSubscriber(modid = NpcsMod.ID, value = Dist.CLIENT)
    public static class Selecao {
        @SubscribeEvent
        public static void clicar(PlayerInteractEvent.RightClickBlock e) {
            if (selNpc < 0) return;
            e.setCanceled(true);
            Minecraft mc = Minecraft.getInstance();
            if (selPrimeiro == null) {
                selPrimeiro = e.getPos();
                if (mc.player != null) mc.player.displayClientMessage(
                        Component.literal("§ePrimeiro canto marcado. Clique no outro canto da área."), false);
            } else {
                Rede.tarefa(selNpc, selTipo, selDetalhe, selPrimeiro, e.getPos());
                selNpc = -1; selPrimeiro = null;
                if (mc.player != null) mc.player.displayClientMessage(
                        Component.literal("§aÁrea selecionada! O NPC já vai trabalhar."), false);
            }
        }
    }

    private static void comecarSelecao(String tipo, String detalhe) {
        selNpc = atual.id(); selTipo = tipo; selDetalhe = detalhe; selPrimeiro = null;
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(null);
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(
                "§eClique com o botão direito em dois cantos para marcar a área."), false);
    }

    public static class DesenhoNpc extends HumanoidMobRenderer<Npc, PlayerModel<Npc>> {
        private static final ResourceLocation[] SKINS = new ResourceLocation[12];
        static {
            for (int i = 0; i < 12; i++)
                SKINS[i] = new ResourceLocation(NpcsMod.ID, "textures/entity/skin" + i + ".png");
        }

        public DesenhoNpc(EntityRendererProvider.Context ctx) {
            super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        }

        @Override public ResourceLocation getTextureLocation(Npc npc) {
            return SKINS[Math.floorMod(npc.pele(), 12)];
        }

        @Override public void render(Npc npc, float yaw, float parcial, PoseStack pose,
                                     MultiBufferSource buffer, int luz) {
            super.render(npc, yaw, parcial, pose, buffer, luz);
        }
    }

    // ---------------- telas ----------------

    private abstract static class TelaBase extends Screen {
        TelaBase() { super(Component.literal(atual.nome())); }
        @Override public boolean isPauseScreen() { return false; }
        @Override public void onClose() {
            if (atual != null) Rede.simples(atual.id(), 4);
            super.onClose();
        }
        void infoEsquerda(GuiGraphics g) {
            int x = 24, y = height / 2 - 70;
            g.fill(x - 8, y - 10, x + 150, y + 92, 0x66000000);
            g.drawString(font, atual.nome(), x, y, 0xFFFFFF);
            g.drawString(font, atual.genero() + ", " + atual.personalidade(), x, y + 16, 0xCCCCCC);
            g.drawString(font, "Idade: " + atual.idade() + " anos", x, y + 32, 0xCCCCCC);
            g.drawString(font, "Estado civil: " + atual.estadoCivil(), x, y + 48, 0xCCCCCC);
            g.drawString(font, "Confiança: " + atual.confianca() + "/100", x, y + 64, 0xFFE080);
            if (atual.divida() > 0)
                g.drawString(font, "Dívida: " + atual.divida() + " esmeraldas", x, y + 80, 0xFF8080);
        }
        Button botao(String texto, int y, Runnable acao) {
            Button b = Button.builder(Component.literal(texto), btn -> acao.run())
                    .bounds(width - 244, y, 220, 20).build();
            addRenderableWidget(b);
            return b;
        }
        void fundo(GuiGraphics g) { renderBackground(g); infoEsquerda(g); }
    }

    private static class MenuNpc extends TelaBase {
        @Override protected void init() {
            int y = height / 2 - 84;
            botao("Conversas", y, () -> Minecraft.getInstance().setScreen(new TelaConversa()));
            botao("Ações", y + 26, () -> Minecraft.getInstance().setScreen(new TelaAcoes()));
            botao("Inventário", y + 52, () -> { Rede.simples(atual.id(), 1); });
            botao("Espere aqui", y + 78, () -> { Rede.simples(atual.id(), 2); onClose(); });
            botao("Me siga", y + 104, () -> { Rede.simples(atual.id(), 3); onClose(); });
            int extra = 130;
            if (atual.divida() > 0) {
                botao("Pagar " + atual.divida() + " esmeraldas", y + extra,
                        () -> { Rede.simples(atual.id(), 0); onClose(); });
                extra += 26;
            }
            botao("Fechar", y + extra, this::onClose);
        }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            fundo(g); super.render(g, mx, my, pt);
        }
    }

    private static class TelaAcoes extends TelaBase {
        @Override protected void init() {
            int y = height / 2 - 84;
            botao("Pegar Madeira", y, () -> Minecraft.getInstance().setScreen(
                    new TelaEscolha("madeira", new String[][]{{"Carvalho", "carvalho"}, {"Pinheiro", "pinheiro"},
                            {"Bétula", "betula"}, {"Selva", "selva"}})));
            botao("Plantar Algo", y + 26, () -> Minecraft.getInstance().setScreen(
                    new TelaEscolha("plantar", new String[][]{{"Trigo", "trigo"}, {"Cenoura", "cenoura"},
                            {"Batata", "batata"}, {"Beterraba", "beterraba"}})));
            botao("Construir", y + 52, () -> Minecraft.getInstance().setScreen(
                    new TelaEscolha("construir", new String[][]{{"Cabana com cama", "cabana"},
                            {"Acampamento", "acampamento"}})));
            botao("Caçar", y + 78, () -> Minecraft.getInstance().setScreen(
                    new TelaEscolha("cacar", new String[][]{{"Porco", "porco"}, {"Vaca", "vaca"},
                            {"Galinha", "galinha"}, {"Ovelha", "ovelha"}})));
            botao("Minerar", y + 104, () -> Minecraft.getInstance().setScreen(
                    new TelaEscolha("minerar", new String[][]{{"Carvão", "carvao"}, {"Ferro", "ferro"},
                            {"Ouro", "ouro"}, {"Diamante", "diamante"}, {"Pedra", "pedra"}})));
            botao("Voltar", y + 130, () -> Minecraft.getInstance().setScreen(new MenuNpc()));
        }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            fundo(g); super.render(g, mx, my, pt);
        }
    }

    private static class TelaEscolha extends TelaBase {
        private final String tipo;
        private final String[][] opcoes;
        TelaEscolha(String tipo, String[][] opcoes) { this.tipo = tipo; this.opcoes = opcoes; }
        @Override protected void init() {
            int y = height / 2 - 84;
            for (String[] op : opcoes) {
                String detalhe = op[1];
                botao(op[0], y, () -> {
                    if (tipo.equals("plantar") || (tipo.equals("construir") && detalhe.equals("cabana")))
                        comecarSelecao(tipo, detalhe);
                    else { Rede.tarefa(atual.id(), tipo, detalhe, null, null); onClose(); }
                });
                y += 26;
            }
            botao("Voltar", y, () -> Minecraft.getInstance().setScreen(new TelaAcoes()));
        }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            fundo(g); super.render(g, mx, my, pt);
        }
    }

    public static class TelaInventario extends AbstractContainerScreen<MenuEquip> {
        public TelaInventario(MenuEquip menu, Inventory inv, Component titulo) {
            super(menu, inv, titulo);
            imageWidth = 200; imageHeight = 222;
        }
        @Override protected void init() {
            super.init();
            addRenderableWidget(Button.builder(Component.literal("Voltar"), b -> {
                onClose();
                if (atual != null) Minecraft.getInstance().setScreen(new MenuNpc());
            }).bounds(leftPos + imageWidth - 64, topPos + 4, 60, 18).build());
        }
        @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
            g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xC0101010);
            String[] rotulos = {"Mão", "Escudo", "Cabeça", "Peito", "Pernas", "Pés"};
            for (int i = 0; i < 6; i++)
                g.drawString(font, rotulos[i], leftPos + 168 - font.width(rotulos[i]),
                        topPos + 22 + i * 18, 0xCCCCCC);
            g.drawString(font, "Mochila", leftPos + 8, topPos + 6, 0xFFFFFF);
        }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            super.render(g, mx, my, pt);
            renderTooltip(g, mx, my);
        }
    }

    private static class TelaConversa extends TelaBase {
        private EditBox campo;

        @Override protected void init() {
            campo = new EditBox(font, width / 2 - 150, height - 44, 240, 20, Component.literal("Mensagem"));
            campo.setMaxLength(200);
            addRenderableWidget(campo);
            setInitialFocus(campo);
            addRenderableWidget(Button.builder(Component.literal("Enviar"), b -> enviar())
                    .bounds(width / 2 + 96, height - 44, 60, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Voltar"),
                    b -> Minecraft.getInstance().setScreen(new MenuNpc()))
                    .bounds(8, 8, 60, 20).build());
        }

        private void enviar() {
            String texto = campo.getValue().trim();
            if (texto.isEmpty()) return;
            HISTORICO.computeIfAbsent(atual.id(), k -> new ArrayList<>()).add("Você: " + texto);
            Rede.falar(atual.id(), texto);
            campo.setValue("");
        }

        @Override public boolean keyPressed(int tecla, int scan, int mods) {
            if (tecla == 257 || tecla == 335) { enviar(); return true; } // Enter
            return super.keyPressed(tecla, scan, mods);
        }

        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            infoEsquerda(g);
            List<String> hist = HISTORICO.getOrDefault(atual.id(), List.of());
            int y = height - 70;
            for (int i = hist.size() - 1; i >= 0 && y > 56; i--) {
                for (var linha : font.split(Component.literal(hist.get(i)), 320)) {
                    g.drawString(font, linha, width / 2 - 160, y, 0xFFFFFF);
                    y -= 11;
                }
                y -= 3;
            }
            super.render(g, mx, my, pt);
        }
    }
}
