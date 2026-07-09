package br.com.botnyx.listeners;

import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.Category;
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
import java.util.EnumSet;

/**
 * Listener responsável por tratar cliques em botões.
 * Gerencia verificação e sistema de tickets.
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

    /** Entrega o cargo de verificação ao usuário que clicou no botão. */
    private void tratarVerificacao(ButtonInteractionEvent evento) {
        Guild guild = evento.getGuild();
        Member membro = evento.getMember();
        if (guild == null || membro == null) return;

        evento.deferReply(true).queue();

        String sql = "SELECT cargo_id FROM verificacao WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guild.getId());
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) {
                evento.getHook().sendMessage("❌ A verificação não está configurada neste servidor.").queue();
                return;
            }

            String cargoId = rs.getString("cargo_id");
            Role cargo = guild.getRoleById(cargoId);

            if (cargo == null) {
                evento.getHook().sendMessage("❌ O cargo de verificação não foi encontrado.").queue();
                return;
            }

            // Verifica se já possui o cargo
            if (membro.getRoles().contains(cargo)) {
                evento.getHook().sendMessage("✅ Você já está verificado(a)!").queue();
                return;
            }

            guild.addRoleToMember(membro, cargo).queue(
                    ok -> evento.getHook().sendMessage("✅ Você foi verificado(a) com sucesso!").queue(),
                    err -> evento.getHook().sendMessage("❌ Não consegui entregar o cargo. Verifique as permissões do bot.").queue()
            );

        } catch (SQLException e) {
            log.error("Erro ao tratar verificação: {}", e.getMessage(), e);
            evento.getHook().sendMessage("❌ Erro interno. Tente novamente.").queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Tickets — Abrir
    // ─────────────────────────────────────────────────────────────────────────

    /** Cria um canal de ticket privado para o usuário. */
    private void tratarAbrirTicket(ButtonInteractionEvent evento) {
        Guild guild = evento.getGuild();
        Member membro = evento.getMember();
        if (guild == null || membro == null) return;

        evento.deferReply(true).queue();

        // Verifica se o usuário já tem um ticket aberto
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

                String categoriaId    = rs.getString("categoria_id");
                String cargoEquipeId  = rs.getString("cargo_equipe_id");
                String titulo         = rs.getString("titulo");

                // Cria o canal de texto privado
                String nomeCanalTicket = "ticket-" + membro.getUser().getName().toLowerCase()
                        .replaceAll("[^a-z0-9-]", "").substring(0, Math.min(20,
                                membro.getUser().getName().toLowerCase().replaceAll("[^a-z0-9-]", "").length()));

                guild.createTextChannel(nomeCanalTicket)
                        .setParent(categoriaId != null ? guild.getCategoryById(categoriaId) : null)
                        .addRolePermissionOverride(guild.getPublicRole().getIdLong(), null, EnumSet.of(Permission.VIEW_CHANNEL))
                        .addMemberPermissionOverride(membro.getIdLong(), EnumSet.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND), null)
                        .queue(canal -> {

                            // Adiciona permissões para a equipe, se configurada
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

                            // Registra o ticket no banco
                            registrarTicket(canal.getId(), guild.getId(), membro.getId());

                            // Envia a mensagem inicial no ticket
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
                                        ok -> evento.getHook().sendMessage("✅ Ticket criado: " + canal.getAsMention()).queue(),
                                        err -> {
                                            log.error("Falha ao enviar mensagem no ticket: {}", err.getMessage());
                                            evento.getHook().sendMessage("⚠️ Canal criado, mas houve erro ao enviar a mensagem inicial.").queue();
                                        }
                                    );
                        }, err -> {
                            log.error("Falha ao criar canal de ticket: {}", err.getMessage());
                            evento.getHook().sendMessage("❌ Não consegui criar o canal do ticket. Verifique as permissões do bot.").queue();
                        });
            }

        } catch (SQLException e) {
            log.error("Erro ao abrir ticket: {}", e.getMessage(), e);
            evento.getHook().sendMessage("❌ Erro ao criar o ticket. Tente novamente.").queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Tickets — Fechar
    // ─────────────────────────────────────────────────────────────────────────

    /** Fecha o ticket deletando o canal após confirmação. */
    private void tratarFecharTicket(ButtonInteractionEvent evento) {
        if (evento.getGuild() == null || evento.getMember() == null) return;

        evento.deferReply(true).queue();

        String canalId = evento.getChannel().getId();
        String guildId = evento.getGuild().getId();

        // Remove o registro do banco
        String sqlDel = "DELETE FROM tickets_abertos WHERE canal_id = ? AND guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sqlDel)) {

            stmt.setString(1, canalId);
            stmt.setString(2, guildId);
            stmt.executeUpdate();

        } catch (SQLException e) {
            log.error("Erro ao fechar ticket no banco: {}", e.getMessage(), e);
        }

        // Envia mensagem de encerramento e deleta o canal após 5 segundos
        EmbedBuilder embed = new EmbedBuilder()
                .setColor(Color.RED)
                .setTitle("🔒 Ticket Encerrado")
                .setDescription("Este ticket foi fechado por " + evento.getMember().getAsMention()
                        + ".\n\nO canal será deletado em **5 segundos**.");

        evento.getHook().sendMessageEmbeds(embed.build()).queue(msg -> {
            TextChannel canal = evento.getChannel().asTextChannel();
            canal.delete().queueAfter(5, java.util.concurrent.TimeUnit.SECONDS);
        });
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
            log.error("Erro ao registrar ticket: {}", e.getMessage(), e);
        }
    }
}
