package br.com.botnyx.managers;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.commands.ajuda.NyxAjuda;
import br.com.botnyx.commands.ajuda.NyxPainel;
import br.com.botnyx.commands.cargo.NyxCargo;
import br.com.botnyx.commands.config.NyxAutoRole;
import br.com.botnyx.commands.config.NyxBoasVindas;
import br.com.botnyx.commands.config.NyxTicket;
import br.com.botnyx.commands.config.NyxVerificacao;
import br.com.botnyx.commands.loja.NyxComprar;
import br.com.botnyx.commands.loja.NyxLojinha;
import br.com.botnyx.commands.moderacao.NyxLimpar;
import br.com.botnyx.commands.moderacao.NyxPing;
import br.com.botnyx.commands.pontos.NyxMensagens;
import br.com.botnyx.commands.pontos.NyxPontos;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gerenciador de comandos do Botnyx.
 * Registra todos os comandos na API do Discord e os mapeia por nome para execução.
 */
public class ComandoManager {

    private static final Logger log = LoggerFactory.getLogger(ComandoManager.class);

    /** Mapa de nome do comando → instância do comando */
    private final Map<String, IComando> comandos = new HashMap<>();

    public ComandoManager() {
        // ── Registra todos os comandos disponíveis ─────────────────────────────
        registrar(new NyxAjuda());
        registrar(new NyxPainel());
        registrar(new NyxAutoRole());
        registrar(new NyxBoasVindas());
        registrar(new NyxVerificacao());
        registrar(new NyxTicket());
        registrar(new NyxMensagens());
        registrar(new NyxPontos());
        registrar(new NyxLojinha());
        registrar(new NyxComprar());
        registrar(new NyxCargo());
        registrar(new NyxLimpar());
        registrar(new NyxPing());
    }

    /** Adiciona um comando ao mapa interno. */
    private void registrar(IComando comando) {
        comandos.put(comando.getDados().getName(), comando);
    }

    /**
     * Envia todos os slash commands ao Discord globalmente.
     * Pode levar até 1 hora para aparecer em todos os servidores.
     */
    public void registrarComandos(JDA jda) {
        List<SlashCommandData> lista = new ArrayList<>();
        comandos.values().forEach(c -> lista.add(c.getDados()));

        jda.updateCommands().addCommands(lista).queue(
                cmds -> log.info("{} comando(s) registrado(s) com sucesso.", cmds.size()),
                erro -> log.error("Falha ao registrar comandos: {}", erro.getMessage())
        );
    }

    /** Retorna o comando correspondente ao nome, ou null se não existir. */
    public IComando obter(String nome) {
        return comandos.get(nome);
    }
}
