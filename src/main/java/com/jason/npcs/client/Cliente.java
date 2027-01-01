package com.jason.npcs.client;

import com.jason.npcs.Npc;
import com.jason.npcs.NpcsMod;
import com.jason.npcs.Rede;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.MirrorModifier;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraftforge.event.TickEvent;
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
    private static int selQuantidade = 4;
    private static final Map<Integer, ModifierLayer<IAnimation>> CAMADAS = new HashMap<>();
    private static final Map<Integer, String> ANIM_ATUAL = new HashMap<>();
    private static final Map<Integer, Boolean> ESPELHADO = new HashMap<>();
    private static final Map<Integer, String> BALOES = new HashMap<>();
    private static final Map<Integer, Long> BALAO_ATE = new HashMap<>();

    public static void receberBalao(Rede.Balao m) {
        BALOES.put(m.id(), m.texto());
        BALAO_ATE.put(m.id(), System.currentTimeMillis() + 6000);
    }

    private static ModifierLayer<IAnimation> camada(Npc npc) {
        return CAMADAS.computeIfAbsent(npc.getId(), k -> new ModifierLayer<>());
    }

    private static void tocarAnim(Npc npc, String nome, boolean espelhar) {
        String chave = nome + (espelhar ? "_e" : "");
        if (chave.equals(ANIM_ATUAL.get(npc.getId()))) return;
        var anim = PlayerAnimationRegistry.getAnimation(new ResourceLocation(NpcsMod.ID, nome));
        if (anim == null) return;
        ModifierLayer<IAnimation> camada = camada(npc);
        boolean tinhaEspelho = ESPELHADO.getOrDefault(npc.getId(), false);
        if (espelhar && !tinhaEspelho) camada.addModifierLast(new MirrorModifier());
        if (!espelhar && tinhaEspelho && camada.size() > 0) camada.removeModifier(camada.size() - 1);
        ESPELHADO.put(npc.getId(), espelhar);
        camada.setAnimation(new KeyframeAnimationPlayer(anim));
        ANIM_ATUAL.put(npc.getId(), chave);
    }

    public static void abrirMenu(Rede.Abrir m) {
        atual = m;
        Minecraft.getInstance().setScreen(new MenuNpc());
    }

    public static void resposta(Rede.Resposta m) {
        HISTORICO.computeIfAbsent(m.id(), k -> new ArrayList<>()).add(m.nome() + ": " + m.texto());
        if (atual != null && atual.id() == m.id())
            atual = new Rede.Abrir(atual.id(), atual.nome(), atual.genero(), atual.personalidade(),
                    m.confianca(), atual.divida(), atual.idade(), atual.estadoCivil(), atual.movimento());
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
    public static class Animacoes {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent ev) {
            if (ev.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) { CAMADAS.clear(); ANIM_ATUAL.clear(); ESPELHADO.clear(); return; }
            for (var e : mc.level.entitiesForRendering()) {
                if (!(e instanceof Npc npc)) continue;
                double vel = Math.abs(npc.getX() - npc.xo) + Math.abs(npc.getZ() - npc.zo);
                boolean combate = npc.getTarget() != null && npc.getTarget().isAlive()
                        && npc.distanceTo(npc.getTarget()) < 5;
                if (npc.swinging && combate && npc.swingTime == 0) {
                    ANIM_ATUAL.remove(npc.getId());
                    tocarAnim(npc, "bater", (npc.tickCount / 13) % 2 == 0);
                } else if (npc.swinging && combate) { /* golpe em andamento, nao reinicia */ }
                else if (npc.swinging) tocarAnim(npc, "trabalhar", false);
                else if (vel > 0.02) tocarAnim(npc, "parado", false); // andar é procedural no modelo
                else tocarAnim(npc, "parado", false);
                camada(npc).tick();
            }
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
                Rede.tarefa(selNpc, selTipo, selDetalhe, selPrimeiro, e.getPos(), selQuantidade);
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
        private static final ResourceLocation[] SKINS_F = new ResourceLocation[6];
        private static final ResourceLocation[] SKINS_M = new ResourceLocation[6];
        static {
            for (int i = 0; i < 6; i++) {
                SKINS_F[i] = new ResourceLocation(NpcsMod.ID, "textures/entity/skin_f" + i + ".png");
                SKINS_M[i] = new ResourceLocation(NpcsMod.ID, "textures/entity/skin_m" + i + ".png");
            }
        }

        public DesenhoNpc(EntityRendererProvider.Context ctx) {
            super(ctx, new ModeloNpc(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        }

        @Override public void render(Npc npc, float yaw, float partial, PoseStack pose,
                                     MultiBufferSource buffer, int luz) {
            super.render(npc, yaw, partial, pose, buffer, luz);
            String texto = BALOES.get(npc.getId());
            if (texto == null || System.currentTimeMillis() > BALAO_ATE.getOrDefault(npc.getId(), 0L)) return;
            var fonte = Minecraft.getInstance().font;
            var linhas = fonte.split(Component.literal(texto), 140);
            pose.pushPose();
            pose.translate(0, npc.getBbHeight() + 0.55, 0);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.02F, -0.02F, 0.02F);
            int largura = 0;
            for (var l : linhas) largura = Math.max(largura, fonte.width(l));
            int altura = linhas.size() * 10;
            var matriz = pose.last().pose();
            var vc = buffer.getBuffer(net.minecraft.client.renderer.RenderType.textBackground());
            vc.vertex(matriz, -largura / 2F - 4, -altura - 4, 0).color(0, 0, 0, 140).uv2(luz).endVertex();
            vc.vertex(matriz, largura / 2F + 4, -altura - 4, 0).color(0, 0, 0, 140).uv2(luz).endVertex();
            vc.vertex(matriz, largura / 2F + 4, 2, 0).color(0, 0, 0, 140).uv2(luz).endVertex();
            vc.vertex(matriz, -largura / 2F - 4, 2, 0).color(0, 0, 0, 140).uv2(luz).endVertex();
            int y = -altura;
            for (var l : linhas) {
                fonte.drawInBatch(l, -fonte.width(l) / 2F, y, 0xFFFFFF, false, matriz, buffer,
                        net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, luz);
                y += 10;
            }
            pose.popPose();
        }

        @Override public ResourceLocation getTextureLocation(Npc npc) {
            return npc.feminino() ? SKINS_F[Math.floorMod(npc.pele(), 6)] : SKINS_M[Math.floorMod(npc.pele(), 6)];
        }
    }

    public static class ModeloNpc extends PlayerModel<Npc> {
        public ModeloNpc(ModelPart raiz) { super(raiz, false); }

        @Override public void setupAnim(Npc npc, float balanco, float qtdBalanco, float idade,
                                        float yawCabeca, float pitchCabeca) {
            super.setupAnim(npc, balanco, qtdBalanco, idade, yawCabeca, pitchCabeca);
            // andar estilo Fresh Animations: pernas/bracos alternando, corpo e cabeca balancando
            if (qtdBalanco > 0.05F) {
                float ciclo = balanco * 0.6662F;
                float amp = Math.min(1F, qtdBalanco) * 1.15F;
                rightLeg.xRot = (float) Math.cos(ciclo) * amp;
                leftLeg.xRot = (float) Math.cos(ciclo + Math.PI) * amp;
                rightArm.xRot = (float) Math.cos(ciclo + Math.PI) * amp * 0.85F;
                leftArm.xRot = (float) Math.cos(ciclo) * amp * 0.85F;
                rightArm.zRot = 0.08F; leftArm.zRot = -0.08F;
                body.yRot = (float) Math.sin(ciclo) * 0.09F * amp;
                body.xRot = 0.06F * amp;
                head.yRot += (float) Math.sin(ciclo) * 0.05F * amp;
                head.xRot += (float) Math.abs(Math.sin(ciclo)) * 0.04F * amp;
                copiarCamadas();
                if (!npc.swinging) return; // andando sem bater: pernas nunca travam
            }
            ModifierLayer<IAnimation> camada = CAMADAS.get(npc.getId());
            if (camada == null || !camada.isActive()) return;
            camada.setupAnim(1F);
            aplicar(camada, "head", head);
            aplicar(camada, "body", body);
            aplicar(camada, "rightArm", rightArm);
            aplicar(camada, "leftArm", leftArm);
            aplicar(camada, "rightLeg", rightLeg);
            aplicar(camada, "leftLeg", leftLeg);
            copiarCamadas();
        }

        private void copiarCamadas() {
            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }

        private void aplicar(ModifierLayer<IAnimation> camada, String nome, ModelPart parte) {
            Vec3f rot = camada.get3DTransform(nome, TransformType.ROTATION, 1F, Vec3f.ZERO);
            parte.xRot += rot.getX();
            parte.yRot += rot.getY();
            parte.zRot += rot.getZ();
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
            if (atual.movimento().equals("esperando"))
                botao("Ande livremente", y + 78, () -> { Rede.simples(atual.id(), 5); onClose(); });
            else
                botao("Espere aqui", y + 78, () -> { Rede.simples(atual.id(), 2); onClose(); });
            if (atual.movimento().equals("seguindo"))
                botao("Ande livremente", y + 104, () -> { Rede.simples(atual.id(), 5); onClose(); });
            else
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
        private int quantidade = 4;
        TelaEscolha(String tipo, String[][] opcoes) { this.tipo = tipo; this.opcoes = opcoes; }
        @Override protected void init() {
            int y = height / 2 - 110;
            // quantidade ao lado, maximo 16
            addRenderableWidget(Button.builder(Component.literal("-"), b -> {
                quantidade = Math.max(1, quantidade - 1); rebuildWidgets();
            }).bounds(width - 244, y, 40, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Quantidade: " + quantidade + " / 16"), b -> {})
                    .bounds(width - 200, y, 136, 20).build());
            addRenderableWidget(Button.builder(Component.literal("+"), b -> {
                quantidade = Math.min(16, quantidade + 1); rebuildWidgets();
            }).bounds(width - 60, y, 36, 20).build());
            y += 26;
            for (String[] op : opcoes) {
                String detalhe = op[1];
                botao(op[0], y, () -> {
                    selQuantidade = quantidade;
                    if (tipo.equals("plantar") || (tipo.equals("construir") && detalhe.equals("cabana")))
                        comecarSelecao(tipo, detalhe);
                    else { Rede.tarefa(atual.id(), tipo, detalhe, null, null, quantidade); onClose(); }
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
            imageWidth = 196; imageHeight = 260;
        }
        @Override protected void init() {
            super.init();
            addRenderableWidget(Button.builder(Component.literal("Voltar"), b -> {
                onClose();
                if (atual != null) Minecraft.getInstance().setScreen(new MenuNpc());
            }).bounds(leftPos + imageWidth - 64, topPos + 4, 60, 18).build());
        }
        @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
            g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xD8202020);
            g.fill(leftPos + 30, topPos + 16, leftPos + 86, topPos + 86, 0xFF000000);
            g.drawString(font, "Crafting", leftPos + 116, topPos + 16, 0xFFFFFF);
            g.drawString(font, "Mochila do NPC", leftPos + 8, topPos + 104, 0xFFFFFF);
            g.drawString(font, "Mão  Escudo", leftPos + 40, topPos + 110, 0xAAAAAA);
            // slots
            for (var slot : menu.slots)
                g.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, 0xFF555555);
            // preview do NPC igual tela do player
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && atual != null
                    && mc.level.getEntity(atual.id()) instanceof net.minecraft.world.entity.LivingEntity vivo) {
                net.minecraft.client.gui.screens.inventory.InventoryScreen
                        .renderEntityInInventoryFollowsMouse(g, leftPos + 58, topPos + 82, 30,
                                leftPos + 58 - mx, topPos + 40 - my, vivo);
            }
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
            List<net.minecraft.util.FormattedCharSequence> linhas = new ArrayList<>();
            for (String msg : hist) linhas.addAll(font.split(Component.literal(msg), 320));
            int inicio = Math.max(0, linhas.size() - 14);
            int y = 64;
            for (int i = inicio; i < linhas.size(); i++) {
                g.drawString(font, linhas.get(i), width / 2 - 160, y, 0xFFFFFF);
                y += 12;
            }
            super.render(g, mx, my, pt);
        }
    }
}
