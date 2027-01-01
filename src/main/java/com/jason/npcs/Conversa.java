package com.jason.npcs;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.Random;

/** Diálogos com personalidade, sentimento e observação do momento. */
public class Conversa {
    private static final Random R = new Random();
    private static final java.util.Map<Integer, String> ASSUNTO = new java.util.HashMap<>();
    private static final java.util.Map<Integer, String> ULTIMA_FALA = new java.util.HashMap<>();

    private static String escolher(String... opcoes) { return opcoes[R.nextInt(opcoes.length)]; }

    private static String tom(Npc npc, String base) {
        if (R.nextDouble() > 0.35) return base; // sem repetir bordao toda hora
        return switch (npc.personalidade()) {
            case "alegre" -> base + escolher(" Que dia bom, né?", " Adoro quando você aparece!");
            case "timida" -> escolher("E-eu... ", "Ah, hmm... ") + base;
            case "corajosa" -> base + escolher(" E se aparecer monstro, eu dou conta.", " Pode vir que eu aguento.");
            case "gananciosa" -> base + escolher(" Falando nisso, esmeraldas são sempre bem-vindas...", " Tudo tem seu preço, sabe?");
            case "gentil" -> base + escolher(" Se precisar de algo, é só pedir.", " Cuide-se, tá?");
            default -> base + escolher(" Enfim...", " Tá, tá, continua...");
        };
    }

    /** Sentidos: o que o NPC ve, ouve e sente agora. */
    private static String sentidos(Npc npc) {
        var perto = npc.level().getEntities(npc, npc.getBoundingBox().inflate(16));
        long animais = perto.stream().filter(e -> e instanceof net.minecraft.world.entity.animal.Animal).count();
        long monstros = perto.stream().filter(e -> e instanceof net.minecraft.world.entity.monster.Monster).count();
        long pessoas = perto.stream().filter(e -> e instanceof Npc).count();
        String bioma = npc.level().getBiome(npc.blockPosition()).unwrapKey()
                .map(k -> k.location().getPath()).orElse("desconhecido");
        if (monstros > 0) return "Consigo ouvir " + monstros + " monstro(s) por perto, tô de olho.";
        if (npc.level().isThundering()) return "Essa trovoada tá me deixando tensa, o céu tá bravo hoje.";
        if (npc.level().isRaining()) return "O cheiro de terra molhada tá forte com essa chuva.";
        if (animais > 0) return "Tem " + animais + " animal(is) pastando aqui perto, dá pra ouvir eles.";
        if (pessoas > 0) return "Tem mais " + pessoas + " pessoa(s) da vila aqui por perto.";
        return switch (bioma) {
            case "plains", "sunflower_plains" -> "Essa planície aberta me dá uma paz, dá pra ver longe.";
            case "forest", "birch_forest", "dark_forest" -> "O cheiro das árvores aqui é bom, mas a sombra esconde coisa.";
            case "desert" -> "Esse calor do deserto seca a garganta rapidinho.";
            case "snowy_plains", "snowy_taiga" -> "Tá um frio de rachar aqui, preciso de fogueira logo.";
            case "beach", "ocean", "river" -> "O barulho da água aqui perto acalma qualquer um.";
            default -> "O lugar aqui tem um cheiro próprio, já me acostumei.";
        };
    }

    private static String observacao(Npc npc, ServerPlayer p) {
        long hora = npc.level().getDayTime() % 24000;
        if (npc.level().isRaining()) return "Essa chuva tá molhando tudo, queria um teto agora.";
        if (hora > 12500 && hora < 23000) return "Já é noite... ouvi uns barulhos estranhos lá fora.";
        if (npc.fome <= 6) return "Meu estômago tá roncando, preciso comer alguma coisa.";
        if (npc.getHealth() < 10) return "Ainda tô me recuperando, não tô nos meus melhores dias.";
        if (hora < 1000) return "Acabei de acordar, o sol tá nascendo bonito hoje.";
        if (npc.confiancaDe(p) >= 60) return "Você já é praticamente da família pra mim.";
        if (npc.confiancaDe(p) < 0) return "Ainda não esqueci o que você fez comigo.";
        return escolher("O vento tá gostoso hoje.", "Vi umas flores novas por aqui mais cedo.",
                "A vila tá tranquila hoje, do jeito que eu gosto.", "Tava pensando na vida antes de você chegar.");
    }

    public static String responder(Npc npc, ServerPlayer p, String texto) {
        String resposta = responderInterno(npc, p, texto);
        ULTIMA_FALA.put(npc.getId(), resposta);
        return resposta;
    }

    private static String responderInterno(Npc npc, ServerPlayer p, String texto) {
        String t = texto.toLowerCase();
        String jogador = p.getName().getString();
        String assunto = ASSUNTO.getOrDefault(npc.getId(), "");
        if (contem(t, "por que", "porque", "como assim", "serio", "sério", "e depois", "continua")) {
            if (assunto.equals("trabalho")) return tom(npc, "Porque é assim que eu ganho a vida aqui: trabalho, recebo esmeraldas e compro o que preciso.");
            if (assunto.equals("medo")) return tom(npc, "Porque de noite os monstros aparecem do nada. Já perdi um acampamento pra um creeper uma vez.");
            if (assunto.equals("vila")) return tom(npc, "Porque aqui tem gente, comida e segurança. Lá fora sozinho é bem mais difícil.");
            if (assunto.equals("fome")) return tom(npc, "Porque passei o dia trabalhando e esqueci de comer direito.");
            return tom(npc, "É só o que eu observo vivendo aqui todo dia, " + jogador + ".");
        }
        if (contem(t, "quantos anos", "sua idade", "idade"))
            return tom(npc, "Tenho " + npc.idade + " anos. " + (npc.idade < 25 ? "Ainda tô aprendendo muita coisa."
                    : "Já vi bastante coisa por esse mundo."));
        if (contem(t, "casado", "casada", "solteiro", "solteira", "namora", "marido", "esposa"))
            return tom(npc, npc.estadoCivil.equals("Casado")
                    ? "Sou " + (npc.feminino() ? "casada" : "casado") + ". Meu par mora por aqui também, a gente se ajuda."
                    : "Sou " + (npc.feminino() ? "solteira" : "solteiro") + " por enquanto. Quem sabe um dia aparece alguém.");
        if (contem(t, "o que voce esta fazendo", "o que você está fazendo", "ta fazendo o que", "tá fazendo o quê", "fazendo agora"))
            return tom(npc, npc.tarefaTipo != null ? "Agora tô no meio de um serviço: " + npc.tarefaTipo
                    + (npc.tarefaDetalhe != null ? " (" + npc.tarefaDetalhe + ")" : "") + ". Quer me mandar outra coisa?"
                    : "Tava só vivendo: procurando comida, madeira, essas coisas. " + observacao(npc, p));
        if (contem(t, "segue", "vem comigo", "me acompanha"))
            return tom(npc, "É só clicar em Me siga no menu que eu vou atrás de você pra onde for.");
        if (contem(t, "espera", "fica aqui", "parado", "parada"))
            return tom(npc, "Se quiser que eu fique, clica em Espere aqui no menu. Fico quietinha no lugar.");
        if (contem(t, "espada", "arco", "escudo", "armadura", "arma", "equipamento"))
            return tom(npc, "Comecei do zero, igual você. Fui pegando madeira, fazendo ferramenta e melhorando. "
                    + "Se quiser me equipar melhor, abre meu inventário e coloca lá.");
        int conf = npc.confiancaDe(p);
        if (contem(t, "sabe como e", "sabe como é", "como e oque", "como é o que", "o que voce quis dizer", "o que você quis dizer", "nao entendi", "não entendi"))
            return tom(npc, "Quis dizer que " + explicarUltima(npc) + ". Faz sentido agora, " + jogador + "?");
        if (contem(t, "nao esta nao", "não está não", "nao ta nao", "não tá não", "discordo", "nada a ver"))
            return tom(npc, escolher("Haha, tá bom, você venceu. Do seu ponto de vista deve ser diferente mesmo.",
                    "Justo. Eu vejo daqui de baixo, você vê de outro ângulo. Me conta como tá pra você."));
        if (contem(t, "salve", "fala ai", "fala aí", "oi", "ola", "olá", "eae", "opa", "bom dia", "boa noite", "boa tarde"))
            return tom(npc, escolher("Oi, " + jogador + "! " + observacao(npc, p),
                    "Opa, " + jogador + "! Que bom te ver. " + observacao(npc, p)));
        if (contem(t, "como voce esta", "como você está", "tudo bem", "como vai", "como ta", "como tá"))
            return tom(npc, npc.fome <= 6 ? "Tô com fome, pra ser sincera. Fora isso, vou levando."
                    : npc.getHealth() < 10 ? "Meio machucada, mas vou melhorar."
                    : escolher("Tô bem! " + observacao(npc, p), "Indo bem, e você, " + jogador + "?"));
        if (contem(t, "seu nome", "como se chama", "quem e voce", "quem é você"))
            return tom(npc, "Eu sou " + npc.nome + ". " + (npc.feminino() ? "Moro por essas bandas" : "Moro por essas bandas")
                    + " e faço um pouco de tudo: planto, caço, minero...");
        if (contem(t, "fome", "comer", "comida")) { ASSUNTO.put(npc.getId(), "fome");
            return tom(npc, npc.fome <= 6 ? "Fome eu tô, e muita! Se tiver uma maçã sobrando, aceito feliz."
                    : "Comi faz pouco tempo, tô satisfeita por enquanto."); }
        if (contem(t, "trabalho", "tarefa", "ajuda", "preciso de voce", "preciso de você"))
            return tom(npc, "É só clicar em Ações e me mandar fazer: plantar, construir, caçar, minerar ou pegar madeira. "
                    + (npc.personalidade().equals("gananciosa") ? "Com pagamento em esmeraldas, claro."
                    : "Depois a gente acerta o pagamento."));
        if (contem(t, "vila", "aldeia", "mora", "casa"))
            return tom(npc, escolher("Gosto daqui. Tem gente boa, comida e trabalho.",
                    "Minha casa é onde eu monto meu acampamento. Às vezes durmo perto da fogueira."));
        if (contem(t, "medo", "monstro", "zumbi", "creeper", "perigo"))
            return tom(npc, npc.personalidade().equals("corajosa")
                    ? "Medo? Eu encaro de espada na mão. Pode deixar comigo."
                    : "Tenho medo sim, principalmente de creeper. Fico perto da luz quando escurece.");
        if (contem(t, "obrigado", "obrigada", "valeu", "agradeco", "agradeço"))
            return tom(npc, escolher("Imagina, foi um prazer!", "De nada, " + jogador + ". Conta comigo."));
        if (contem(t, "bonita", "bonito", "linda", "lindo", "gata", "gato", "amo voce", "amo você", "gosto de voce", "gosto de você")) {
            npc.ganharConfianca(p, 2);
            return tom(npc, escolher("Ai, para... você me deixa sem graça.", "Haha, obrigada pelo elogio, " + jogador + "."));
        }
        if (contem(t, "burra", "burro", "feia", "feio", "idiota", "cala a boca", "odeio voce", "odeio você")) {
            npc.ganharConfianca(p, -5);
            return escolher("Que grosseria... não precisava disso.", "Tá bom, então. Vou fingir que não ouvi.",
                    "Se for pra falar assim, prefiro ficar quieta.");
        }
        if (contem(t, "tchau", "adeus", "fui", "ate mais", "até mais"))
            return tom(npc, escolher("Até mais, " + jogador + "! Se cuida por aí.", "Tchau! Volta quando quiser conversar."));
        if (contem(t, "esmeralda", "preco", "preço", "quanto custa", "pagamento"))
            return tom(npc, npc.divida > 0 ? "Você me deve " + npc.divida + " esmeraldas pelo último serviço."
                    : "Depende do serviço: plantar e madeira são baratinhos, construir é o mais caro.");
        if (contem(t, "confianca", "confiança", "amigo", "amiga", "relacionamento"))
            return tom(npc, conf >= 60 ? "Confio em você de olhos fechados, " + jogador + "."
                    : conf >= 30 ? "Já te considero amigo. Pode até mexer na minha mochila."
                    : conf >= 10 ? "A gente tá se conhecendo. Continue assim que a confiança cresce."
                    : "Ainda tô te conhecendo. Conversar, dar presentes e pagar certinho ajuda muito.");
        if (t.endsWith("?"))
            return tom(npc, escolher("Boa pergunta... acho que sim, mas não tenho certeza.",
                    "Hmm, nunca parei pra pensar nisso. " + observacao(npc, p),
                    "Depende do dia. Hoje? " + observacao(npc, p)));
        if (t.endsWith("?") || contem(t, "onde", "quando", "quem", "qual", "voce gosta", "você gosta", "acha que")) {
            return tom(npc, escolher(
                "Boa pergunta, " + jogador + ". Do que eu vivo aqui, acho que sim. " + sentidos(npc),
                "Hmm, nunca tinha pensado nisso desse jeito. " + observacao(npc, p) + " E você, o que acha?",
                "Se eu tivesse que apostar, diria que depende do dia. Hoje, " + sentidos(npc).toLowerCase()));
        }
        return tom(npc, escolher(
            "Entendi, " + jogador + ". " + sentidos(npc) + " Me conta mais disso.",
            "Faz sentido. " + observacao(npc, p),
            "Sei como é. " + sentidos(npc)));
    }

    private static String explicarUltima(Npc npc) {
        String ultima = ULTIMA_FALA.getOrDefault(npc.getId(), "");
        if (ultima.contains("vila")) return "a vila anda calma, sem monstro nem confusão, e isso pra mim é um dia bom";
        if (ultima.contains("flores")) return "reparei nas flores novas aqui perto e achei bonito, só isso";
        if (ultima.contains("medo")) return "eu me garanto contra os monstros daqui, não fico tremendo à toa";
        if (ultima.contains("fome")) return "trabalhei o dia todo e meu estômago tá cobrando";
        return "é só o que eu vivo aqui todo dia, trabalhando e sobrevivendo igual você";
    }

    private static boolean contem(String t, String... palavras) {
        for (String p : palavras) if (t.contains(p)) return true;
        return false;
    }

    public static String agradecer(Npc npc, Item item) {
        if (item == Items.GOLDEN_APPLE) return tom(npc, "Uma maçã dourada?! Você é incrível, obrigada!");
        if (item == Items.DIAMOND) return tom(npc, "Um diamante pra mim? Vou guardar com carinho!");
        if (item == Items.APPLE) return tom(npc, "Maçã! Adoro. Obrigada pelo presente.");
        if (item == Items.EMERALD) return tom(npc, "Esmeralda sempre cai bem. Obrigada!");
        return tom(npc, "Obrigada pelo presente, de verdade.");
    }

    public static String aoAceitarTarefa(Npc npc, String tipo, String detalhe) {
        String oque = switch (tipo) {
            case "plantar" -> "plantar " + detalhe;
            case "construir" -> detalhe.equals("cabana") ? "construir a cabana" : "montar o acampamento";
            case "cacar" -> "caçar " + detalhe;
            case "minerar" -> "minerar " + detalhe;
            case "madeira" -> "pegar madeira de " + detalhe;
            default -> "fazer isso";
        };
        return tom(npc, escolher("Pode deixar, vou " + oque + " agora mesmo.",
                "Beleza, " + oque + " é comigo. Já volto com o serviço feito."));
    }

    public static String aoReceberPagamento(Npc npc) {
        return tom(npc, escolher("Recebido! Prazer fazer negócio com você.",
                "Perfeito, pagamento certinho. Quando precisar, é só chamar."));
    }

    public static String papoEntreNpcs(Npc a, Npc b) {
        return escolher(
                "Ei, " + b.nome + ", viu como o dia tá bonito?",
                b.nome + ", você também ouviu aquele barulho ontem à noite?",
                "Tô pensando em plantar mais trigo, " + b.nome + ". O que acha?",
                b.nome + ", se eu caçar um porco, a gente divide a carne?",
                "Cuidado com os creepers hoje, " + b.nome + ".",
                b.nome + ", sua fogueira de ontem tava ótima, dormi que nem pedra.");
    }
}
