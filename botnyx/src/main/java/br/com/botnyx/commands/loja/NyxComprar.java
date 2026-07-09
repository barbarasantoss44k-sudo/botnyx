package br.com.botnyx.commands.loja;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Comando /nyxcomprar — permite ao usuário comprar um item da lojinha com seus pontos.
 *
 * A transação de compra é atômica: o débito de pontos e a verificação de saldo
 * ocorrem em uma única transação SQLite com rollback em caso de falha.
 */
public class NyxComprar implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxComprar.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxcomprar", "Compra um item da lojinha usando seus pontos.")
                .addOption(OptionType.STRING, "produto", "Nome exato do produto que deseja comprar.", true)
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        String nomeProduto = evento.getOption("produto").getAsString();
        String guildId     = evento.getGuild().getId();
        String userId      = evento.getUser().getId();
        Member membro      = evento.getMember();

        // Defere a resposta para ter tempo de executar as operações de DB
        evento.deferReply().queue(hook -> {
            try (Connection conn = DatabaseManager.conectar()) {

                // ── Inicia transação atômica ───────────────────────────────────────
                conn.setAutoCommit(false);

                try {
                    // 1. Busca o produto
                    String sqlProduto = "SELECT * FROM loja_produtos WHERE guild_id = ? AND LOWER(nome) = LOWER(?)";
                    String nome;
                    int preco;
                    String cargoId;

                    try (PreparedStatement stmt = conn.prepareStatement(sqlProduto)) {
                        stmt.setString(1, guildId);
                        stmt.setString(2, nomeProduto);
                        ResultSet rs = stmt.executeQuery();

                        if (!rs.next()) {
                            conn.rollback();
                            hook.sendMessage("❌ Produto \"" + nomeProduto + "\" não encontrado na lojinha.").queue();
                            return;
                        }

                        nome    = rs.getString("nome");
                        preco   = rs.getInt("preco");
                        cargoId = rs.getString("cargo_id");
                    }

                    // 2. Debita os pontos condicionalmente (atômico: falha se saldo insuficiente)
                    //    UPDATE com condição retorna 0 linhas se pontos < preço — sem leitura separada.
                    String sqlDebito = """
                        UPDATE pontos
                        SET pontos = pontos - ?
                        WHERE user_id = ? AND guild_id = ? AND pontos >= ?
                    """;

                    int linhasAfetadas;
                    try (PreparedStatement stmt = conn.prepareStatement(sqlDebito)) {
                        stmt.setInt(1, preco);
                        stmt.setString(2, userId);
                        stmt.setString(3, guildId);
                        stmt.setInt(4, preco);
                        linhasAfetadas = stmt.executeUpdate();
                    }

                    if (linhasAfetadas == 0) {
                        // Busca o saldo real para mostrar na mensagem de erro
                        long saldoAtual = 0;
                        try (PreparedStatement sp = conn.prepareStatement(
                                "SELECT pontos FROM pontos WHERE user_id = ? AND guild_id = ?")) {
                            sp.setString(1, userId);
                            sp.setString(2, guildId);
                            ResultSet rp = sp.executeQuery();
                            if (rp.next()) saldoAtual = rp.getLong("pontos");
                        }
                        conn.rollback();

                        hook.sendMessageEmbeds(new EmbedBuilder()
                                .setColor(Color.RED)
                                .setTitle("❌ Pontos Insuficientes")
                                .addField("Seus pontos", String.valueOf(saldoAtual), true)
                                .addField("Necessário",  String.valueOf(preco), true)
                                .setDescription("Você precisa de mais **" + (preco - saldoAtual)
                                        + " pontos** para comprar este item.")
                                .build()).queue();
                        return;
                    }

                    // 3. Confirma a transação de débito
                    conn.commit();

                    // 4. Busca o saldo restante (fora da transação — somente leitura)
                    long saldoRestante = 0;
                    try (PreparedStatement sp = conn.prepareStatement(
                            "SELECT pontos FROM pontos WHERE user_id = ? AND guild_id = ?")) {
                        sp.setString(1, userId);
                        sp.setString(2, guildId);
                        ResultSet rp = sp.executeQuery();
                        if (rp.next()) saldoRestante = rp.getLong("pontos");
                    }

                    // 5. Entrega o cargo (se configurado) — falha aqui NÃO reverte os pontos
                    //    pois o débito já foi commitado; logamos o erro claramente
                    final String cargoIdFinal   = cargoId;
                    final String nomeFinal       = nome;
                    final long saldoFinal        = saldoRestante;
                    final int precoFinal         = preco;

                    if (cargoId != null) {
                        Role cargo = evento.getGuild().getRoleById(cargoId);
                        if (cargo != null) {
                            evento.getGuild().addRoleToMember(membro, cargo).queue(
                                    ok -> enviarConfirmacao(hook, nomeFinal, precoFinal, saldoFinal, cargoIdFinal),
                                    err -> {
                                        log.error("Falha ao entregar cargo após compra de '{}': {}", nomeFinal, err.getMessage());
                                        // Informa o usuário que o cargo não pôde ser entregue mas os pontos foram debitados
                                        hook.sendMessageEmbeds(new EmbedBuilder()
                                                .setColor(new Color(255, 165, 0))
                                                .setTitle("⚠️ Compra Realizada — Problema no Cargo")
                                                .setDescription("Seus **" + precoFinal + " pontos** foram debitados, mas não consegui entregar o cargo.\n"
                                                        + "Entre em contato com um administrador.")
                                                .addField("💰 Saldo restante", String.valueOf(saldoFinal), true)
                                                .build()).queue();
                                    }
                            );
                        } else {
                            log.warn("Cargo {} não encontrado para produto '{}'", cargoId, nomeFinal);
                            enviarConfirmacao(hook, nomeFinal, precoFinal, saldoFinal, null);
                        }
                    } else {
                        enviarConfirmacao(hook, nomeFinal, precoFinal, saldoFinal, null);
                    }

                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }

            } catch (SQLException e) {
                log.error("Erro ao processar compra: {}", e.getMessage(), e);
                hook.sendMessage("❌ Erro ao processar a compra. Tente novamente.").queue();
            }
        }, err -> log.error("Falha ao deferir resposta de /nyxcomprar: {}", err.getMessage()));
    }

    /** Envia o embed de confirmação de compra bem-sucedida. */
    private void enviarConfirmacao(net.dv8tion.jda.api.interactions.InteractionHook hook,
                                   String nome, int preco, long saldo, String cargoId) {
        String cargoMencao = cargoId != null ? "<@&" + cargoId + ">" : "Nenhum";
        hook.sendMessageEmbeds(new EmbedBuilder()
                .setColor(new Color(255, 204, 0))
                .setTitle("🛒 Compra Realizada!")
                .setDescription("Você comprou **" + nome + "** com sucesso!")
                .addField("💰 Pontos gastos",   String.valueOf(preco), true)
                .addField("💰 Saldo restante",  String.valueOf(saldo), true)
                .addField("🎭 Cargo recebido",  cargoMencao, true)
                .setFooter("Botnyx • Lojinha")
                .build()).queue();
    }
}
