package br.com.botnyx.commands.pontos;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Comandos de pontos:
 *   /nyxpontos ver       — exibe pontos do usuário
 *   /nyxpontos adicionar — adiciona pontos (admin)
 *   /nyxpontos remover   — remove pontos (admin)
 */
public class NyxPontos implements IComando {

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxpontos", "Gerencia o sistema de pontos.")
                .addSubcommands(
                        new SubcommandData("ver", "Vê a quantidade de pontos de um membro.")
                                .addOption(OptionType.USER, "usuário", "O membro a consultar (padrão: você).", false),

                        new SubcommandData("adicionar", "Adiciona pontos para um membro. (Admin)")
                                .addOption(OptionType.USER, "usuário", "O membro que receberá os pontos.", true)
                                .addOption(OptionType.INTEGER, "quantidade", "Quantidade de pontos a adicionar.", true),

                        new SubcommandData("remover", "Remove pontos de um membro. (Admin)")
                                .addOption(OptionType.USER, "usuário", "O membro que perderá os pontos.", true)
                                .addOption(OptionType.INTEGER, "quantidade", "Quantidade de pontos a remover.", true)
                )
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        String sub = evento.getSubcommandName();
        if (sub == null) return;

        switch (sub) {
            case "ver"       -> verPontos(evento);
            case "adicionar" -> modificarPontos(evento, true);
            case "remover"   -> modificarPontos(evento, false);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    private void verPontos(SlashCommandInteractionEvent evento) {
        User alvo = evento.getOption("usuário") != null
                ? evento.getOption("usuário").getAsUser()
                : evento.getUser();

        String guildId = evento.getGuild().getId();
        String sql = "SELECT pontos, mensagens FROM pontos WHERE user_id = ? AND guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, alvo.getId());
            stmt.setString(2, guildId);
            ResultSet rs = stmt.executeQuery();

            long pontos    = 0, mensagens = 0;
            if (rs.next()) {
                pontos    = rs.getLong("pontos");
                mensagens = rs.getLong("mensagens");
            }

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(new Color(255, 204, 0))
                    .setAuthor(alvo.getAsTag(), null, alvo.getEffectiveAvatarUrl())
                    .setTitle("⭐ Pontos")
                    .addField("Pontos", String.valueOf(pontos), true)
                    .addField("Mensagens", String.valueOf(mensagens), true)
                    .setFooter("Botnyx • Ganhe pontos enviando mensagens!");

            evento.replyEmbeds(embed.build()).queue();

        } catch (SQLException e) {
            evento.reply("❌ Erro ao buscar pontos. Tente novamente.").setEphemeral(true).queue();
        }
    }

    private void modificarPontos(SlashCommandInteractionEvent evento, boolean adicionar) {
        // Verifica permissão de administrador
        if (!evento.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            evento.reply("❌ Você precisa ser **Administrador** para usar este comando.")
                    .setEphemeral(true).queue();
            return;
        }

        User alvo        = evento.getOption("usuário").getAsUser();
        long quantidade  = evento.getOption("quantidade").getAsLong();
        String guildId   = evento.getGuild().getId();

        if (quantidade <= 0) {
            evento.reply("❌ A quantidade deve ser maior que zero.").setEphemeral(true).queue();
            return;
        }

        // Cria ou atualiza o registro
        String sqlUpsert = """
            INSERT INTO pontos (user_id, guild_id, pontos, mensagens)
            VALUES (?, ?, ?, 0)
            ON CONFLICT(user_id, guild_id) DO UPDATE SET
                pontos = MAX(0, pontos + excluded.pontos)
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sqlUpsert)) {

            long delta = adicionar ? quantidade : -quantidade;
            stmt.setString(1, alvo.getId());
            stmt.setString(2, guildId);
            stmt.setLong(3, delta);
            stmt.executeUpdate();

            String acao = adicionar ? "adicionados" : "removidos";
            String sinal = adicionar ? "+" : "-";

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(adicionar ? new Color(0, 204, 100) : new Color(220, 50, 50))
                    .setTitle("⭐ Pontos " + (adicionar ? "Adicionados" : "Removidos"))
                    .setDescription(sinal + quantidade + " pontos foram " + acao
                            + " para " + alvo.getAsMention() + ".")
                    .setFooter("Por: " + evento.getUser().getAsTag());

            evento.replyEmbeds(embed.build()).queue();

        } catch (SQLException e) {
            evento.reply("❌ Erro ao atualizar pontos. Tente novamente.").setEphemeral(true).queue();
        }
    }
}
