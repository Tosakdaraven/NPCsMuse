package com.jason.npcs;

import com.jason.npcs.client.Cliente;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class Rede {
    private static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(NpcsMod.ID, "rede"), () -> "1", "1"::equals, "1"::equals);

    /** Servidor -> cliente: abrir o menu do NPC. */
    public record Abrir(int id, String nome, String genero, String personalidade, int confianca, int divida, int idade, String estadoCivil, String movimento) {}
    /** Servidor -> cliente: resposta da conversa. */
    public record Resposta(int id, String nome, String texto, int confianca) {}
    /** Cliente -> servidor: mensagem da conversa. */
    public record Falar(int id, String texto) {}
    /** Cliente -> servidor: mandar tarefa. tipo/detalhe + área selecionada (ou -1). */
    public record Tarefa(int id, String tipo, String detalhe, BlockPos a, BlockPos b, int quantidade) {}
    /** Cliente -> servidor: pagar dívida (0) ou abrir inventário (1). */
    public record Simples(int id, int acao) {}
    public record Balao(int id, String texto) {}

    static void registrar() {
        CANAL.registerMessage(0, Abrir.class,
                (m, b) -> { b.writeVarInt(m.id()); b.writeUtf(m.nome()); b.writeUtf(m.genero());
                        b.writeUtf(m.personalidade()); b.writeVarInt(m.confianca()); b.writeVarInt(m.divida());
                        b.writeVarInt(m.idade()); b.writeUtf(m.estadoCivil()); b.writeUtf(m.movimento()); },
                b -> new Abrir(b.readVarInt(), b.readUtf(), b.readUtf(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(), b.readUtf()),
                (m, ctx) -> { ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> Cliente.abrirMenu(m))); ctx.get().setPacketHandled(true); },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CANAL.registerMessage(1, Resposta.class,
                (m, b) -> { b.writeVarInt(m.id()); b.writeUtf(m.nome()); b.writeUtf(m.texto()); b.writeVarInt(m.confianca()); },
                b -> new Resposta(b.readVarInt(), b.readUtf(), b.readUtf(), b.readVarInt()),
                (m, ctx) -> { ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> Cliente.resposta(m))); ctx.get().setPacketHandled(true); },
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CANAL.registerMessage(2, Falar.class,
                (m, b) -> { b.writeVarInt(m.id()); b.writeUtf(m.texto(), 256); },
                b -> new Falar(b.readVarInt(), b.readUtf(256)),
                (m, ctx) -> { ctx.get().enqueueWork(() -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null && p.level().getEntity(m.id()) instanceof Npc npc) npc.conversar(p, m.texto());
                }); ctx.get().setPacketHandled(true); },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CANAL.registerMessage(3, Tarefa.class,
                (m, b) -> { b.writeVarInt(m.id()); b.writeUtf(m.tipo()); b.writeUtf(m.detalhe());
                        b.writeBoolean(m.a() != null);
                        if (m.a() != null) { b.writeBlockPos(m.a()); b.writeBlockPos(m.b()); }
                        b.writeVarInt(m.quantidade()); },
                b -> { int id = b.readVarInt(); String t = b.readUtf(), d = b.readUtf();
                        boolean tem = b.readBoolean();
                        BlockPos a = tem ? b.readBlockPos() : null, bb = tem ? b.readBlockPos() : null;
                        return new Tarefa(id, t, d, a, bb, b.readVarInt()); },
                (m, ctx) -> { ctx.get().enqueueWork(() -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null && p.level().getEntity(m.id()) instanceof Npc npc)
                        npc.receberTarefa(p, m.tipo(), m.detalhe(), m.a(), m.b(), m.quantidade());
                }); ctx.get().setPacketHandled(true); },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CANAL.registerMessage(5, Balao.class,
                (m, b) -> { b.writeVarInt(m.id()); b.writeUtf(m.texto()); },
                b -> new Balao(b.readVarInt(), b.readUtf()),
                (m, ctx) -> { ctx.get().enqueueWork(() -> Cliente.receberBalao(m)); ctx.get().setPacketHandled(true); });
        CANAL.registerMessage(4, Simples.class,
                (m, b) -> { b.writeVarInt(m.id()); b.writeByte(m.acao()); },
                b -> new Simples(b.readVarInt(), b.readByte()),
                (m, ctx) -> { ctx.get().enqueueWork(() -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null && p.level().getEntity(m.id()) instanceof Npc npc) {
                        switch (m.acao()) {
                            case 0 -> npc.pagar(p);
                            case 1 -> npc.abrirInventario(p);
                            case 2 -> npc.esperar(p);
                            case 3 -> npc.seguir(p);
                            case 5 -> npc.andarLivre(p);
                            default -> npc.liberar(p);
                        }
                    }
                }); ctx.get().setPacketHandled(true); },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void abrir(ServerPlayer p, Abrir m) { CANAL.send(PacketDistributor.PLAYER.with(() -> p), m); }
    static void responder(ServerPlayer p, Resposta m) { CANAL.send(PacketDistributor.PLAYER.with(() -> p), m); }
    public static void balao(Npc npc, String texto) {
        CANAL.send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY.with(() -> npc),
                new Balao(npc.getId(), texto));
    }

    public static void falar(int id, String texto) { CANAL.sendToServer(new Falar(id, texto)); }
    public static void tarefa(int id, String tipo, String detalhe, BlockPos a, BlockPos b, int quantidade) {
        CANAL.sendToServer(new Tarefa(id, tipo, detalhe, a, b, quantidade));
    }
    public static void simples(int id, int acao) { CANAL.sendToServer(new Simples(id, acao)); }
}
