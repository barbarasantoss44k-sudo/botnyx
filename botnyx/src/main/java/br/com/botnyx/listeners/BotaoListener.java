package br.com.botnyx.listeners;

import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;

/**
 * Listener responsável por tratar cliques em botões.
 * Gerencia: verificação de membros, abertura e fechamento de tickets.
 */
public class BotaoListener extends ListenerAdapter {

    private static final Logger log = LoggerFactory.getLogger(BotaoListener.class);

    @Override
    public void onButtonInteraction(ButtonInteractionEvent evento) {
        String id = evento.getComponentId();

        if (id.equals("verificar")) {
            tratarVerificacao(evento);
        } else if (id.equals("abrir_ticket")) {
            tratarAbrirTicket(evento);
        } else if (id.startsWith("fechar_ticket:")) {
            tratarFecharTicket(evento);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Verificação
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Processa o clique no botão de verificação.
     *
     * Fluxo:
     *  1. Carrega cargo_final, cargo_inicial e canal_logs do banco
     *  2. Se o membro já tem cargo_final → já está verificado
     *  3. Se cargo_inicial configurado e membro o possui →
     *       remove cargo_inicial + adiciona cargo_final em UMA única requisição REST
     *  4. Caso contrário, apenas adiciona cargo_final
     *  5. Registra no canal de logs, se configurado
     */
    private void tratarVerificacao(ButtonInteractionEvent evento) {
        Guild  guild  = evento.getGuild();
        Member membro = evento.getMember();
        if (guild == null || membro == null) return;

        evento.deferReply(true).queue();

        String sql = """
            SELECT cargo_id, cargo_inicial_id, canal_logs_id
            FROM verificacao WHERE guild_id = ?
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guild.getId());
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) {
                evento.getHook().sendMessage(
                        "❌ A verificação não está configurada neste servidor."
                ).queue();
                return;
            }

            String cargoFinalId   = rs.getString("cargo_id");
            String cargoInicialId = rs.getString("cargo_inicial_id");
            String canalLogsId    = rs.getString("canal_logs_id");

            Role cargoFinal = guild.getRoleById(cargoFinalId);
            if (cargoFinal == null) {
                evento.getHook().sendMessage(
                        "❌ O cargo de verificação não foi encontrado. Peça a um administrador para reconfigurar com `/nyxverificacao configurar`."
                ).queue();
                return;
            }

            // Já verificado: possui o cargo final
            if (membro.getRoles().contains(cargoFinal)) {
                evento.getHook().sendMessage("✅ Você já está verificado(a)!").queue();
                return;
            }

            Role cargoInicial = cargoInicialId != null ? guild.getRoleById(cargoInicialId) : null;

            if (cargoInicial != null && membro.getRoles().contains(cargoInicial)) {
                // ── Troca atômica: remove cargo inicial + adiciona cargo final em 1 requisição ──
                guild.modifyMemberRoles(membro, List.of(cargoFinal), List.of(cargoInicial)).queue(
                        ok -> {
                            evento.getHook().sendMessageEmbeds(new EmbedBuilder()
                                    .setColor(new Color(0, 204, 100))
                                    .setTitle("✅ Verificado com sucesso!")
                                    .setDescription("Você agora tem acesso completo ao servidor, " + membro.getAsMention() + "!")
                                    .setFooter("Botnyx • Verificação")
                                    .build()).queue();
                            registrarLog(guild, canalLogsId, membro, cargoInicial, cargoFinal);
                        },
                        err -> {
                            log.error("[Verificação] Falha ao trocar cargos de {}: {}", membro.getUser().getAsTag(), err.getMessage());
                            evento.getHook().sendMessage(
                                    "❌ Não consegui aplicar os cargos. Verifique se o bot tem permissão **Gerenciar Cargos** e se seus cargos estão na hierarquia correta."
                            ).queue();
                        }
                );
            } else {
                // ── Apenas adiciona o cargo final (sem cargo inicial configurado ou usuário não o possui) ──
                guild.addRoleToMember(membro, cargoFinal).queue(
                        ok -> {
                            evento.getHook().sendMessageEmbeds(new EmbedBuilder()
                                    .setColor(new Color(0, 204, 100))
                                    .setTitle("✅ Verificado com sucesso!")
                                    .setDescription("Você agora tem acesso completo ao servidor, " + membro.getAsMention() + "!")
                                    .setFooter("Botnyx • Verificação")
                                    .build()).queue();
                            registrarLog(guild, canalLogsId, membro, null, cargoFinal);
                        },
                        err -> {
                            log.error("[Verificação] Falha ao entregar cargo a {}: {}", membro.getUser().getAsTag(), err.getMessage());
                            evento.getHook().sendMessage(
                                    "❌ Não consegui entregar o cargo de verificação. Verifique as permissões do bot."
                            ).queue();
                        }
                );
            }

        } catch (SQLException e) {
            log.error("[Verificação] Erro interno: {}", e.getMessage(), e);
            evento.getHook().sendMessage("❌ Erro interno. Tente novamente em instantes.").queue();
        }
    }

    /**
     * Registra a ação de verificação no canal de logs, se configurado.
     */
    private void registrarLog(Guild guild, String canalLogsId,
                               Member membro, Role cargoRemovido, Role cargoAdicionado) {
        if (canalLogsId == null) return;
        TextChannel canalLogs = guild.getTextChannelById(canalLogsId);
        if (canalLogs == null) return;

        EmbedBuilder logEmbed = new EmbedBuilder()
                .setColor(new Color(0, 180, 80))
                .setTitle("🔰 Membro Verificado")
                .addField("Membro",          membro.getAsMention(), true)
                .addField("Cargo adicionado", cargoAdicionado.getAsMention(), true)
                .addField("Cargo removido",
                        cargoRemovido != null ? cargoRemovido.getAsMention() : "Nenhum", true)
                .setThumbnail(membro.getUser().getEffectiveAvatarUrl())
                .setTimestamp(Instant.now())
                .setFooter("Botnyx • Logs de Verificação");

        canalLogs.sendMessageEmbeds(logEmbed.build()).queue(
                ok  -> {},
                err -> log.warn("[Verificação] Falha ao enviar log: {}", err.getMessage())
        );
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Tickets — Abrir
    // ─────────────────────────────────────────────────────────────────────────

    /** Cria um canal de ticket privado para o usuário. */
    private void tratarAbrirTicket(ButtonInteractionEvent evento) {
        Guild  guild  = evento.getGuild();
        Member membro = evento.getMember();
        if (guild == null || membro == null) return;

        evento.deferReply(true).queue();

        String sqlVerifica = "SELECT canal_id FROM tickets_abertos WHERE guild_id = ? AND user_id = ?";
        String sqlConfig   = "SELECT * FROM tickets_config WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar()) {

            // Verifica ticket existente
            try (PreparedStatement stmt = conn.prepareStatement(sqlVerifica)) {
                stmt.setString(1, guild.getId());
                stmt.setString(2, membro.getId());
                ResultSet rs = stmt.executeQuery();
                if (rs.next()) {
                    String canalExistente = rs.getString("canal_id");
                    evento.getHook().sendMessage(
                            "❌ Você já possui um ticket aberto: <#" + canalExistente + ">"
                    ).queue();
                    return;
                }
            }

            // Busca configurações do ticket
            try (PreparedStatement stmt = conn.prepareStatement(sqlConfig)) {
                stmt.setString(1, guild.getId());
                ResultSet rs = stmt.executeQuery();
                if (!rs.next()) {
                    evento.getHook().sendMessage("❌ O sistema de tickets não está configurado.").queue();
                    return;
                }

                String categoriaId   = rs.getString("categoria_id");
                String cargoEquipeId = rs.getString("cargo_equipe_id");
                String titulo        = rs.getString("titulo");

                // Nome do canal (sanitizado)
                String nomeBase = membro.getUser().getName().toLowerCase()
                        .replaceAll("[^a-z0-9-]", "");
                if (nomeBase.isEmpty()) nomeBase = membro.getId();
                String nomeCanalTicket = "ticket-" + nomeBase.substring(0, Math.min(20, nomeBase.length()));

                guild.createTextChannel(nomeCanalTicket)
                        .setParent(categoriaId != null ? guild.getCategoryById(categoriaId) : null)
                        .addRolePermissionOverride(guild.getPublicRole().getIdLong(),
                                null, EnumSet.of(Permission.VIEW_CHANNEL))
                        .addMemberPermissionOverride(membro.getIdLong(),
                                EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND), null)
                        .queue(canal -> {

                            // Permissões da equipe de suporte
                            if (cargoEquipeId != null) {
                                Role cargoEquipe = guild.getRoleById(cargoEquipeId);
                                if (cargoEquipe != null) {
                                    canal.getManager().putRolePermissionOverride(
                                            cargoEquipe.getIdLong(),
                                            EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND),
                                            null
                                    ).queue();
                                }
                            }

                            // Persiste o ticket
                            registrarTicket(canal.getId(), guild.getId(), membro.getId());

                            // Mensagem inicial
                            EmbedBuilder embed = new EmbedBuilder()
                                    .setColor(new Color(88, 101, 242))
                                    .setTitle("🎫 " + titulo)
                                    .setDescription("Olá " + membro.getAsMention() + ", sua solicitação foi aberta!\n\n"
                                            + "Nossa equipe responderá em breve. Descreva seu problema abaixo.")
                                    .setFooter("Botnyx • Sistema de Tickets");

                            Button fecharBtn = Button.danger("fechar_ticket:" + membro.getId(), "🔒 Fechar Ticket");

                            canal.sendMessageEmbeds(embed.build())
                                    .addActionRow(fecharBtn)
                                    .queue(
                                            ok  -> evento.getHook().sendMessage("✅ Ticket criado: " + canal.getAsMention()).queue(),
                                            err -> {
                                                log.error("[Ticket] Falha ao enviar mensagem inicial: {}", err.getMessage());
                                                evento.getHook().sendMessage("⚠️ Canal criado, mas houve erro ao enviar a mensagem inicial.").queue();
                                            }
                                    );
                        }, err -> {
                            log.error("[Ticket] Falha ao criar canal: {}", err.getMessage());
                            evento.getHook().sendMessage(
                                    "❌ Não consegui criar o canal do ticket. Verifique as permissões do bot."
                            ).queue();
                        });
            }

        } catch (SQLException e) {
            log.error("[Ticket] Erro ao abrir ticket: {}", e.getMessage(), e);
            evento.getHook().sendMessage("❌ Erro ao criar o ticket. Tente novamente.").queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Tickets — Fechar
    // ─────────────────────────────────────────────────────────────────────────

    /** Fecha o ticket deletando o canal após 5 segundos. */
    private void tratarFecharTicket(ButtonInteractionEvent evento) {
        if (evento.getGuild() == null || evento.getMember() == null) return;

        evento.deferReply(true).queue();

        String canalId = evento.getChannel().getId();
        String guildId = evento.getGuild().getId();

        String sqlDel = "DELETE FROM tickets_abertos WHERE canal_id = ? AND guild_id = ?";
        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sqlDel)) {

            stmt.setString(1, canalId);
            stmt.setString(2, guildId);
            stmt.executeUpdate();

        } catch (SQLException e) {
            log.error("[Ticket] Erro ao fechar ticket no banco: {}", e.getMessage(), e);
        }

        EmbedBuilder embed = new EmbedBuilder()
                .setColor(Color.RED)
                .setTitle("🔒 Ticket Encerrado")
                .setDescription("Este ticket foi fechado por " + evento.getMember().getAsMention()
                        + ".\n\nO canal será deletado em **5 segundos**.");

        evento.getHook().sendMessageEmbeds(embed.build()).queue(msg ->
                evento.getChannel().asTextChannel().delete()
                        .queueAfter(5, java.util.concurrent.TimeUnit.SECONDS,
                                ok  -> {},
                                err -> log.warn("[Ticket] Falha ao deletar canal {}: {}", canalId, err.getMessage()))
        );
    }

    /** Persiste um ticket aberto no banco de dados. */
    private void registrarTicket(String canalId, String guildId, String userId) {
        String sql = "INSERT OR IGNORE INTO tickets_abertos (canal_id, guild_id, user_id, criado_em) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, canalId);
            stmt.setString(2, guildId);
            stmt.setString(3, userId);
            stmt.setLong(4, System.currentTimeMillis());
            stmt.executeUpdate();
        } catch (SQLException e) {
            log.error("[Ticket] Erro ao registrar ticket: {}", e.getMessage(), e);
        }
    }
}
