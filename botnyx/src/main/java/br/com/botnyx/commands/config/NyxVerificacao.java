package br.com.botnyx.commands.config;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Comando /nyxverificacao — sistema completo de verificação de membros.
 *
 * Subcomandos:
 *  - configurar → salva config + envia painel com botão
 *  - editar     → atualiza campos e edita o painel existente
 *  - remover    → remove config e deleta o painel
 *  - status     → exibe a configuração atual
 *
 * Fluxo ao clicar em "Verificar" (tratado em BotaoListener):
 *   1. Verifica se o membro tem o cargo_inicial (se configurado)
 *   2. Remove cargo_inicial + adiciona cargo_final em uma única requisição REST
 *   3. Informa se o membro já está verificado
 *   4. Registra a ação no canal_logs (se configurado)
 */
public class NyxVerificacao implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxVerificacao.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxverificacao", "Gerencia o sistema de verificação de membros.")
                .addSubcommands(

                        new SubcommandData("configurar", "Configura o painel de verificação e o envia no canal escolhido.")
                                .addOption(OptionType.CHANNEL, "canal",
                                        "Canal onde o painel de verificação será enviado.", true)
                                .addOption(OptionType.ROLE, "cargo_final",
                                        "Cargo entregue ao membro após verificação (ex.: Verificado).", true)
                                .addOption(OptionType.ROLE, "cargo_inicial",
                                        "Cargo removido ao verificar (ex.: Não Verificado). Opcional.", false)
                                .addOption(OptionType.CHANNEL, "canal_logs",
                                        "Canal para registrar verificações. Opcional.", false)
                                .addOption(OptionType.STRING, "titulo",
                                        "Título do painel (padrão: ✅ Verificação).", false)
                                .addOption(OptionType.STRING, "descricao",
                                        "Descrição do painel.", false),

                        new SubcommandData("editar", "Edita a configuração existente e atualiza o painel.")
                                .addOption(OptionType.ROLE, "cargo_final",
                                        "Novo cargo final de verificação.", false)
                                .addOption(OptionType.ROLE, "cargo_inicial",
                                        "Novo cargo inicial a ser removido.", false)
                                .addOption(OptionType.CHANNEL, "canal_logs",
                                        "Novo canal de logs.", false)
                                .addOption(OptionType.STRING, "titulo",
                                        "Novo título do painel.", false)
                                .addOption(OptionType.STRING, "descricao",
                                        "Nova descrição do painel.", false),

                        new SubcommandData("remover",
                                "Remove a configuração de verificação e apaga o painel enviado."),

                        new SubcommandData("status",
                                "Exibe a configuração atual do sistema de verificação.")
                )
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        String sub = evento.getSubcommandName();
        if (sub == null) return;

        switch (sub) {
            case "configurar" -> configurar(evento);
            case "editar"     -> editar(evento);
            case "remover"    -> remover(evento);
            case "status"     -> status(evento);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subcomando: configurar
    // ─────────────────────────────────────────────────────────────────────────

    private void configurar(SlashCommandInteractionEvent evento) {
        var canalOpt = evento.getOption("canal");
        var cargoFinalOpt = evento.getOption("cargo_final");
        if (canalOpt == null || cargoFinalOpt == null) return;

        var destino = canalOpt.getAsChannel();
        if (destino.getType() != ChannelType.TEXT) {
            evento.reply("❌ O canal de verificação precisa ser um canal de texto.").setEphemeral(true).queue();
            return;
        }

        Role   cargoFinal   = cargoFinalOpt.getAsRole();
        Role   cargoInicial = evento.getOption("cargo_inicial") != null
                ? evento.getOption("cargo_inicial").getAsRole() : null;
        String canalLogsId  = obterIdCanal(evento.getOption("canal_logs"));
        String guildId      = evento.getGuild().getId();
        String titulo       = obterStr(evento.getOption("titulo"),   "✅ Verificação");
        String descricao    = obterStr(evento.getOption("descricao"),
                "Clique no botão abaixo para verificar sua conta e ter acesso ao servidor.");
        var bot = evento.getGuild().getSelfMember();

        // Verificações de permissão
        if (!bot.hasPermission(Permission.MANAGE_ROLES)) {
            evento.reply("❌ Não tenho a permissão **Gerenciar Cargos**.").setEphemeral(true).queue();
            return;
        }
        if (!bot.canInteract(cargoFinal)) {
            evento.reply("❌ Meu cargo precisa estar **acima** de " + cargoFinal.getAsMention()
                    + " na hierarquia.").setEphemeral(true).queue();
            return;
        }

        // Monta o embed do painel
        EmbedBuilder embed = montarEmbedPainel(titulo, descricao, cargoInicial, cargoFinal);
        Button btnVerificar = Button.success("verificar", "✅  Verificar");

        // Envia o painel ao canal de destino
        destino.asTextChannel().sendMessageEmbeds(embed.build())
                .addActionRow(btnVerificar)
                .queue(mensagem -> {
                    // Salva no banco de dados (UPSERT)
                    String sql = """
                        INSERT INTO verificacao
                            (guild_id, canal_id, cargo_id, cargo_inicial_id, canal_logs_id,
                             titulo, descricao, mensagem_id)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(guild_id) DO UPDATE SET
                            canal_id         = excluded.canal_id,
                            cargo_id         = excluded.cargo_id,
                            cargo_inicial_id = excluded.cargo_inicial_id,
                            canal_logs_id    = excluded.canal_logs_id,
                            titulo           = excluded.titulo,
                            descricao        = excluded.descricao,
                            mensagem_id      = excluded.mensagem_id
                    """;
                    try (Connection conn = DatabaseManager.conectar();
                         PreparedStatement stmt = conn.prepareStatement(sql)) {

                        stmt.setString(1, guildId);
                        stmt.setString(2, destino.getId());
                        stmt.setString(3, cargoFinal.getId());
                        stmt.setString(4, cargoInicial != null ? cargoInicial.getId() : null);
                        stmt.setString(5, canalLogsId);
                        stmt.setString(6, titulo);
                        stmt.setString(7, descricao);
                        stmt.setString(8, mensagem.getId());
                        stmt.executeUpdate();

                        EmbedBuilder resposta = new EmbedBuilder()
                                .setColor(new Color(0, 204, 100))
                                .setTitle("✅ Verificação Configurada")
                                .setDescription("Painel enviado em " + destino.getAsMention() + ".")
                                .addField("Cargo final",   cargoFinal.getAsMention(), true)
                                .addField("Cargo inicial",
                                        cargoInicial != null ? cargoInicial.getAsMention() : "Não configurado", true)
                                .addField("Logs",
                                        canalLogsId != null ? "<#" + canalLogsId + ">" : "Desativado", true)
                                .setFooter("Botnyx • Verificação");

                        evento.replyEmbeds(resposta.build()).setEphemeral(true).queue();

                    } catch (SQLException e) {
                        log.error("Erro ao salvar verificação: {}", e.getMessage(), e);
                        evento.reply("⚠️ Painel enviado, mas houve erro ao salvar no banco de dados.")
                                .setEphemeral(true).queue();
                    }
                }, err -> {
                    log.error("Falha ao enviar painel de verificação: {}", err.getMessage());
                    evento.reply("❌ Não consegui enviar o painel. Verifique as permissões do bot no canal.")
                            .setEphemeral(true).queue();
                });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subcomando: editar
    // ─────────────────────────────────────────────────────────────────────────

    private void editar(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();

        // Verifica se há configuração existente
        String sqlBusca = """
            SELECT cargo_id, cargo_inicial_id, canal_logs_id, canal_id,
                   titulo, descricao, mensagem_id
            FROM verificacao WHERE guild_id = ?
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement buscaStmt = conn.prepareStatement(sqlBusca)) {

            buscaStmt.setString(1, guildId);
            ResultSet rs = buscaStmt.executeQuery();

            if (!rs.next()) {
                evento.reply("❌ Nenhuma verificação configurada. Use `/nyxverificacao configurar` primeiro.")
                        .setEphemeral(true).queue();
                return;
            }

            // Valores atuais do banco
            String cargoFinalIdAtual   = rs.getString("cargo_id");
            String cargoInicialIdAtual = rs.getString("cargo_inicial_id");
            String canalLogsIdAtual    = rs.getString("canal_logs_id");
            String canalIdAtual        = rs.getString("canal_id");
            String tituloAtual         = rs.getString("titulo");
            String descricaoAtual      = rs.getString("descricao");
            String mensagemIdAtual     = rs.getString("mensagem_id");

            // Aplica os valores fornecidos (ou mantém os atuais)
            var cargoFinalOpt   = evento.getOption("cargo_final");
            var cargoInicialOpt = evento.getOption("cargo_inicial");
            var canalLogsOpt    = evento.getOption("canal_logs");
            var tituloOpt       = evento.getOption("titulo");
            var descricaoOpt    = evento.getOption("descricao");

            // Ao menos um campo precisa ser informado
            if (cargoFinalOpt == null && cargoInicialOpt == null && canalLogsOpt == null
                    && tituloOpt == null && descricaoOpt == null) {
                evento.reply("❌ Forneça ao menos um campo para editar.").setEphemeral(true).queue();
                return;
            }

            String novoCargoFinalId   = cargoFinalOpt   != null ? cargoFinalOpt.getAsRole().getId()   : cargoFinalIdAtual;
            String novoCargoInicialId = cargoInicialOpt != null ? cargoInicialOpt.getAsRole().getId()  : cargoInicialIdAtual;
            String novoCanalLogsId    = canalLogsOpt    != null ? obterIdCanal(canalLogsOpt)           : canalLogsIdAtual;
            String novoTitulo         = tituloOpt       != null ? tituloOpt.getAsString()              : tituloAtual;
            String novaDescricao      = descricaoOpt    != null ? descricaoOpt.getAsString()           : descricaoAtual;

            // ── Validação de permissões para os cargos alterados ──────────────────
            var bot = evento.getGuild().getSelfMember();
            if (!bot.hasPermission(Permission.MANAGE_ROLES)) {
                evento.reply("❌ Não tenho a permissão **Gerenciar Cargos**. Conceda esta permissão ao bot.")
                        .setEphemeral(true).queue();
                return;
            }
            if (cargoFinalOpt != null) {
                Role r = cargoFinalOpt.getAsRole();
                if (!bot.canInteract(r)) {
                    evento.reply("❌ Meu cargo precisa estar **acima** de " + r.getAsMention()
                            + " na hierarquia para poder gerenciá-lo.").setEphemeral(true).queue();
                    return;
                }
            }
            if (cargoInicialOpt != null) {
                Role r = cargoInicialOpt.getAsRole();
                if (!bot.canInteract(r)) {
                    evento.reply("❌ Meu cargo precisa estar **acima** de " + r.getAsMention()
                            + " para poder removê-lo dos membros.").setEphemeral(true).queue();
                    return;
                }
            }

            // Atualiza o banco
            String sqlAtualiza = """
                UPDATE verificacao
                SET cargo_id = ?, cargo_inicial_id = ?, canal_logs_id = ?,
                    titulo = ?, descricao = ?
                WHERE guild_id = ?
            """;

            try (PreparedStatement atuStmt = conn.prepareStatement(sqlAtualiza)) {
                atuStmt.setString(1, novoCargoFinalId);
                atuStmt.setString(2, novoCargoInicialId);
                atuStmt.setString(3, novoCanalLogsId);
                atuStmt.setString(4, novoTitulo);
                atuStmt.setString(5, novaDescricao);
                atuStmt.setString(6, guildId);
                atuStmt.executeUpdate();
            }

            // Tenta editar a mensagem do painel existente
            Role cargoFinal   = evento.getGuild().getRoleById(novoCargoFinalId);
            Role cargoInicial = novoCargoInicialId != null ? evento.getGuild().getRoleById(novoCargoInicialId) : null;

            if (mensagemIdAtual != null && canalIdAtual != null && cargoFinal != null) {
                TextChannel canal = evento.getGuild().getTextChannelById(canalIdAtual);
                if (canal != null) {
                    EmbedBuilder embedAtualizado = montarEmbedPainel(novoTitulo, novaDescricao, cargoInicial, cargoFinal);
                    canal.editMessageEmbedsById(mensagemIdAtual, embedAtualizado.build()).queue(
                            ok -> log.info("[Verificação] Painel atualizado no canal {} do servidor {}.", canalIdAtual, guildId),
                            err -> log.warn("[Verificação] Não foi possível editar o painel existente: {}", err.getMessage())
                    );
                }
            }

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(88, 101, 242))
                    .setTitle("✏️ Verificação Atualizada")
                    .setDescription("Configuração salva e painel atualizado.")
                    .addField("Cargo final",   "<@&" + novoCargoFinalId + ">", true)
                    .addField("Cargo inicial",
                            novoCargoInicialId != null ? "<@&" + novoCargoInicialId + ">" : "Não configurado", true)
                    .addField("Logs",
                            novoCanalLogsId != null ? "<#" + novoCanalLogsId + ">" : "Desativado", true)
                    .setFooter("Botnyx • Verificação")
                    .build()).setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao editar verificação: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao salvar as alterações. Tente novamente.").setEphemeral(true).queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subcomando: remover
    // ─────────────────────────────────────────────────────────────────────────

    private void remover(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();

        // Busca o canal e mensagem para deletar o painel
        String sqlBusca = "SELECT canal_id, mensagem_id FROM verificacao WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement buscaStmt = conn.prepareStatement(sqlBusca)) {

            buscaStmt.setString(1, guildId);
            ResultSet rs = buscaStmt.executeQuery();

            if (!rs.next()) {
                evento.reply("⚠️ Nenhuma configuração de verificação encontrada neste servidor.")
                        .setEphemeral(true).queue();
                return;
            }

            String canalId    = rs.getString("canal_id");
            String mensagemId = rs.getString("mensagem_id");

            // Tenta deletar a mensagem do painel
            if (canalId != null && mensagemId != null) {
                TextChannel canal = evento.getGuild().getTextChannelById(canalId);
                if (canal != null) {
                    canal.deleteMessageById(mensagemId).queue(
                            ok  -> log.info("[Verificação] Painel deletado no canal {} do servidor {}.", canalId, guildId),
                            err -> log.warn("[Verificação] Não foi possível deletar o painel: {}", err.getMessage())
                    );
                }
            }

            // Remove do banco de dados
            String sqlDel = "DELETE FROM verificacao WHERE guild_id = ?";
            try (PreparedStatement delStmt = conn.prepareStatement(sqlDel)) {
                delStmt.setString(1, guildId);
                delStmt.executeUpdate();
            }

            evento.reply("✅ Configuração de verificação removida e painel excluído (se existia).")
                    .setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao remover verificação: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao remover a configuração. Tente novamente.").setEphemeral(true).queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subcomando: status
    // ─────────────────────────────────────────────────────────────────────────

    private void status(SlashCommandInteractionEvent evento) {
        String sql = """
            SELECT cargo_id, cargo_inicial_id, canal_id, canal_logs_id,
                   titulo, descricao, mensagem_id
            FROM verificacao WHERE guild_id = ?
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, evento.getGuild().getId());
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) {
                evento.reply("⚠️ Nenhuma verificação configurada. Use `/nyxverificacao configurar`.")
                        .setEphemeral(true).queue();
                return;
            }

            String cargoFinalId   = rs.getString("cargo_id");
            String cargoInicialId = rs.getString("cargo_inicial_id");
            String canalId        = rs.getString("canal_id");
            String canalLogsId    = rs.getString("canal_logs_id");
            String titulo         = rs.getString("titulo");
            String descricao      = rs.getString("descricao");
            String mensagemId     = rs.getString("mensagem_id");

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(new Color(88, 101, 242))
                    .setTitle("🔐 Sistema de Verificação — Status")
                    .addField("Canal do painel",   canalId  != null ? "<#" + canalId + ">"         : "—", true)
                    .addField("Cargo final",        cargoFinalId   != null ? "<@&" + cargoFinalId + ">"   : "—", true)
                    .addField("Cargo inicial",      cargoInicialId != null ? "<@&" + cargoInicialId + ">" : "Não configurado", true)
                    .addField("Canal de logs",      canalLogsId != null ? "<#" + canalLogsId + ">"  : "Desativado", true)
                    .addField("Título",             titulo   != null ? titulo   : "—", false)
                    .addField("Descrição",          descricao != null ? descricao : "—", false)
                    .addField("ID da mensagem",     mensagemId != null ? "`" + mensagemId + "`"     : "—", false)
                    .setFooter("Botnyx • Verificação");

            evento.replyEmbeds(embed.build()).setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao buscar status de verificação: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao buscar status. Tente novamente.").setEphemeral(true).queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Utilitários
    // ─────────────────────────────────────────────────────────────────────────

    /** Monta o embed do painel de verificação com os dados fornecidos. */
    public static EmbedBuilder montarEmbedPainel(String titulo, String descricao,
                                                  Role cargoInicial, Role cargoFinal) {
        EmbedBuilder embed = new EmbedBuilder()
                .setColor(new Color(88, 101, 242))
                .setTitle(titulo)
                .setDescription(descricao)
                .addField("🎭 Cargo verificado", cargoFinal.getAsMention(), true);

        if (cargoInicial != null) {
            embed.addField("🔄 Cargo removido", cargoInicial.getAsMention(), true);
        }

        embed.setFooter("Botnyx • Verificação");
        return embed;
    }

    private static String obterStr(OptionMapping opt, String padrao) {
        return opt != null ? opt.getAsString() : padrao;
    }

    private static String obterIdCanal(OptionMapping opt) {
        if (opt == null) return null;
        var canal = opt.getAsChannel();
        return canal.getType() == ChannelType.TEXT ? canal.getId() : null;
    }
}
