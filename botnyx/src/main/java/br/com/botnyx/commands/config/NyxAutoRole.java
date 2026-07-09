package br.com.botnyx.commands.config;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Comando /nyxautorole — gerencia o cargo automático para novos membros.
 *
 * Subcomandos:
 *  - configurar <cargo>  → define o cargo a ser dado ao entrar
 *  - remover             → remove a configuração de auto role
 *  - ver                 → exibe a configuração atual
 */
public class NyxAutoRole implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxAutoRole.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxautorole", "Gerencia o cargo automático entregue a novos membros.")
                .addSubcommands(
                        new SubcommandData("configurar", "Define o cargo que todo novo membro receberá ao entrar.")
                                .addOption(OptionType.ROLE, "cargo",
                                        "Cargo a ser entregue automaticamente (ex.: Não Verificado).", true),

                        new SubcommandData("remover", "Remove a configuração de auto role deste servidor."),

                        new SubcommandData("ver", "Exibe o cargo automático configurado atualmente.")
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
            case "remover"    -> remover(evento);
            case "ver"        -> ver(evento);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subcomando: configurar
    // ─────────────────────────────────────────────────────────────────────────

    private void configurar(SlashCommandInteractionEvent evento) {
        Role   cargo    = evento.getOption("cargo").getAsRole();
        String guildId  = evento.getGuild().getId();
        var    bot      = evento.getGuild().getSelfMember();

        // Verificação 1: o bot tem permissão Gerenciar Cargos?
        if (!bot.hasPermission(Permission.MANAGE_ROLES)) {
            evento.reply("❌ Não tenho a permissão **Gerenciar Cargos**. Conceda esta permissão ao bot.")
                    .setEphemeral(true).queue();
            return;
        }

        // Verificação 2: o cargo do bot está acima do cargo selecionado?
        if (!bot.canInteract(cargo)) {
            evento.reply("❌ Meu cargo precisa estar **acima** de " + cargo.getAsMention()
                            + " na hierarquia de cargos do servidor.")
                    .setEphemeral(true).queue();
            return;
        }

        // Verificação 3: não é o cargo @everyone?
        if (cargo.isPublicRole()) {
            evento.reply("❌ Não é possível configurar o cargo **@everyone** como auto role.")
                    .setEphemeral(true).queue();
            return;
        }

        String sql = """
            INSERT INTO auto_role (guild_id, cargo_id)
            VALUES (?, ?)
            ON CONFLICT(guild_id) DO UPDATE SET cargo_id = excluded.cargo_id
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            stmt.setString(2, cargo.getId());
            stmt.executeUpdate();

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(0, 204, 100))
                    .setTitle("✅ Auto Role Configurado")
                    .setDescription("Todo novo membro receberá automaticamente o cargo " + cargo.getAsMention() + " ao entrar.")
                    .addField("⚠️ Atenção", "Certifique-se de que o intent **Server Members** está ativado no portal do Discord.", false)
                    .setFooter("Botnyx • Auto Role")
                    .build()).setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao salvar auto role: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao salvar a configuração. Tente novamente.").setEphemeral(true).queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subcomando: remover
    // ─────────────────────────────────────────────────────────────────────────

    private void remover(SlashCommandInteractionEvent evento) {
        String sql = "DELETE FROM auto_role WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, evento.getGuild().getId());
            int linhas = stmt.executeUpdate();

            if (linhas == 0) {
                evento.reply("⚠️ Nenhuma configuração de auto role encontrada para este servidor.")
                        .setEphemeral(true).queue();
            } else {
                evento.reply("✅ Configuração de auto role removida. Novos membros não receberão mais cargo automático.")
                        .setEphemeral(true).queue();
            }

        } catch (SQLException e) {
            log.error("Erro ao remover auto role: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao remover a configuração. Tente novamente.").setEphemeral(true).queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subcomando: ver
    // ─────────────────────────────────────────────────────────────────────────

    private void ver(SlashCommandInteractionEvent evento) {
        String sql = "SELECT cargo_id FROM auto_role WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, evento.getGuild().getId());
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) {
                evento.reply("⚠️ Nenhum auto role configurado. Use `/nyxautorole configurar` para definir um.")
                        .setEphemeral(true).queue();
                return;
            }

            String cargoId = rs.getString("cargo_id");
            String mencao  = "<@&" + cargoId + ">";

            // Verifica se o cargo ainda existe no servidor
            Role cargo = evento.getGuild().getRoleById(cargoId);
            String status = cargo != null ? "✅ Cargo encontrado" : "⚠️ Cargo não encontrado no servidor (foi deletado?)";

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(88, 101, 242))
                    .setTitle("🎭 Auto Role — Configuração Atual")
                    .addField("Cargo configurado", mencao, true)
                    .addField("Status",             status, true)
                    .setFooter("Botnyx • Auto Role")
                    .build()).setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao buscar auto role: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao buscar a configuração. Tente novamente.").setEphemeral(true).queue();
        }
    }
}
