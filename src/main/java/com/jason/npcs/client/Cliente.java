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
                    m.confianca(), atual.divida());
    }

    @Mod.EventBusSubscriber(modid = NpcsMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Registro {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(NpcsMod.NPC.get(), DesenhoNpc::new);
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
        void titulo(GuiGraphics g) {
            g.drawCenteredString(font, atual.nome() + " (" + atual.genero() + ", " + atual.personalidade() + ")",
                    width / 2, 24, 0xFFFFFF);
            g.drawCenteredString(font, "Confiança: " + atual.confianca() + "/100"
                    + (atual.divida() > 0 ? "   Dívida: " + atual.divida() + " esmeraldas" : ""),
                    width / 2, 38, 0xFFE080);
        }
        Button botao(String texto, int y, Runnable acao) {
            Button b = Button.builder(Component.literal(texto), btn -> acao.run())
                    .bounds(width / 2 - 110, y, 220, 20).build();
            addRenderableWidget(b);
            return b;
        }
    }

    private static class MenuNpc extends TelaBase {
        @Override protected void init() {
            int y = height / 2 - 70;
            botao("Conversas", y, () -> Minecraft.getInstance().setScreen(new TelaConversa()));
            botao("Ações", y + 26, () -> Minecraft.getInstance().setScreen(new TelaAcoes()));
            botao("Inventário", y + 52, () -> { Rede.simples(atual.id(), 1); onClose(); });
            if (atual.divida() > 0)
                botao("Pagar " + atual.divida() + " esmeraldas", y + 78,
                        () -> { Rede.simples(atual.id(), 0); onClose(); });
            botao("Fechar", y + (atual.divida() > 0 ? 104 : 78), this::onClose);
        }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g); titulo(g); super.render(g, mx, my, pt);
        }
    }

    private static class TelaAcoes extends TelaBase {
        @Override protected void init() {
            int y = height / 2 - 96;
            botao("Plantar trigo (marcar área)", y, () -> comecarSelecao("plantar", "trigo"));
            botao("Plantar cenoura (marcar área)", y + 24, () -> comecarSelecao("plantar", "cenoura"));
            botao("Plantar batata (marcar área)", y + 48, () -> comecarSelecao("plantar", "batata"));
            botao("Construir cabana (marcar área)", y + 72, () -> comecarSelecao("construir", "cabana"));
            botao("Montar acampamento aqui", y + 96, () -> { Rede.tarefa(atual.id(), "construir", "acampamento", null, null); onClose(); });
            botao("Caçar porco", y + 120, () -> { Rede.tarefa(atual.id(), "cacar", "porco", null, null); onClose(); });
            botao("Caçar vaca", y + 144, () -> { Rede.tarefa(atual.id(), "cacar", "vaca", null, null); onClose(); });
            botao("Minerar carvão", y + 168, () -> { Rede.tarefa(atual.id(), "minerar", "carvao", null, null); onClose(); });
            botao("Minerar ferro", y + 192, () -> { Rede.tarefa(atual.id(), "minerar", "ferro", null, null); onClose(); });
            botao("Pegar madeira de carvalho", y + 216, () -> { Rede.tarefa(atual.id(), "madeira", "carvalho", null, null); onClose(); });
            botao("Pegar madeira de pinheiro", y + 240, () -> { Rede.tarefa(atual.id(), "madeira", "pinheiro", null, null); onClose(); });
            botao("Voltar", y + 264, () -> Minecraft.getInstance().setScreen(new MenuNpc()));
        }
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g); titulo(g); super.render(g, mx, my, pt);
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
            titulo(g);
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
