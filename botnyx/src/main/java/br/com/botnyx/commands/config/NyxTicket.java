package br.com.botnyx.commands.config;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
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

/**
 * Comandos de tickets:
 *   /nyxticket configurar — salva as configurações do sistema
 *   /nyxticket abrir      — envia o painel de abertura de tickets
 *   /nyxticket editar     — edita configurações já existentes
 */
public class NyxTicket implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxTicket.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxticket", "Gerencia o sistema de tickets.")
                .addSubcommands(
                        new SubcommandData("configurar", "Configura o sistema de tickets.")
                                .addOption(OptionType.CHANNEL,  "categoria",    "Categoria onde os tickets serão criados.", false)
                                .addOption(OptionType.ROLE,     "cargo_equipe", "Cargo com acesso a todos os tickets.", false)
                                .addOption(OptionType.STRING,   "titulo",       "Título do painel de tickets.", false)
                                .addOption(OptionType.STRING,   "descricao",    "Descrição do painel.", false)
                                .addOption(OptionType.STRING,   "cor",          "Cor do embed em hex (ex: #5865F2).", false)
                                .addOption(OptionType.STRING,   "emoji",        "Emoji do botão (padrão: 🎫).", false),

                        new SubcommandData("abrir", "Envia o painel de abertura de tickets em um canal.")
                                .addOption(OptionType.CHANNEL, "canal", "Canal onde o painel será enviado.", true),

                        new SubcommandData("editar", "Edita as configurações do sistema de tickets.")
                                .addOption(OptionType.CHANNEL,  "categoria",    "Nova categoria dos tickets.", false)
                                .addOption(OptionType.ROLE,     "cargo_equipe", "Novo cargo da equipe.", false)
                                .addOption(OptionType.STRING,   "titulo",       "Novo título.", false)
                                .addOption(OptionType.STRING,   "descricao",    "Nova descrição.", false)
                                .addOption(OptionType.STRING,   "cor",          "Nova cor em hex.", false)
                                .addOption(OptionType.STRING,   "emoji",        "Novo emoji do botão.", false)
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
            case "abrir"      -> abrir(evento);
            case "editar"     -> editar(evento);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    private void configurar(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();

        String categoriaId   = evento.getOption("categoria")    != null ? evento.getOption("categoria").getAsChannel().getId()       : null;
        String cargoEquipeId = evento.getOption("cargo_equipe") != null ? evento.getOption("cargo_equipe").getAsRole().getId()        : null;
        String titulo        = evento.getOption("titulo")       != null ? evento.getOption("titulo").getAsString()                   : "🎫 Suporte";
        String descricao     = evento.getOption("descricao")    != null ? evento.getOption("descricao").getAsString()               : "Clique no botão abaixo para abrir um ticket de suporte.";
        String cor           = evento.getOption("cor")          != null ? evento.getOption("cor").getAsString()                     : "#5865F2";
        String emoji         = evento.getOption("emoji")        != null ? evento.getOption("emoji").getAsString()                   : "🎫";

        String sql = """
            INSERT INTO tickets_config (guild_id, categoria_id, cargo_equipe_id, titulo, descricao, cor, emoji)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(guild_id) DO UPDATE SET
                categoria_id    = excluded.categoria_id,
                cargo_equipe_id = excluded.cargo_equipe_id,
                titulo          = excluded.titulo,
                descricao       = excluded.descricao,
                cor             = excluded.cor,
                emoji           = excluded.emoji
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            stmt.setString(2, categoriaId);
            stmt.setString(3, cargoEquipeId);
            stmt.setString(4, titulo);
            stmt.setString(5, descricao);
            stmt.setString(6, cor);
            stmt.setString(7, emoji);
            stmt.executeUpdate();

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(0, 204, 100))
                    .setTitle("✅ Sistema de Tickets Configurado")
                    .setDescription("Use `/nyxticket abrir` para enviar o painel ao canal desejado.")
                    .build()).setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao configurar ticket: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao salvar configuração.").setEphemeral(true).queue();
        }
    }

    private void abrir(SlashCommandInteractionEvent evento) {
        var canalOpt = evento.getOption("canal");
        if (canalOpt == null) return;

        var destino = canalOpt.getAsChannel();
        if (destino.getType() != ChannelType.TEXT) {
            evento.reply("❌ O canal precisa ser um canal de texto.").setEphemeral(true).queue();
            return;
        }

        String guildId = evento.getGuild().getId();
        String sql = "SELECT * FROM tickets_config WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            ResultSet rs = stmt.executeQuery();

            if (!rs.next()) {
                evento.reply("❌ Configure o sistema de tickets antes com `/nyxticket configurar`.")
                        .setEphemeral(true).queue();
                return;
            }

            String titulo    = rs.getString("titulo");
            String descricao = rs.getString("descricao");
            String corHex    = rs.getString("cor");
            String emoji     = rs.getString("emoji");

            Color cor;
            try { cor = Color.decode(corHex); } catch (Exception e) { cor = new Color(88, 101, 242); }

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(cor)
                    .setTitle(titulo)
                    .setDescription(descricao)
                    .setFooter("Botnyx • Sistema de Tickets");

            Button btnAbrir = Button.primary("abrir_ticket", emoji + " Abrir Ticket");

            destino.asTextChannel().sendMessageEmbeds(embed.build())
                    .addActionRow(btnAbrir)
                    .queue(msg -> evento.replyEmbeds(new EmbedBuilder()
                            .setColor(new Color(0, 204, 100))
                            .setDescription("✅ Painel de tickets enviado em " + destino.getAsMention() + ".")
                            .build()).setEphemeral(true).queue());

        } catch (SQLException e) {
            log.error("Erro ao abrir painel de ticket: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao enviar o painel.").setEphemeral(true).queue();
        }
    }

    private void editar(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();

        // Verifica se existe configuração
        String sqlSel = "SELECT guild_id FROM tickets_config WHERE guild_id = ?";
        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement sel = conn.prepareStatement(sqlSel)) {
            sel.setString(1, guildId);
            if (!sel.executeQuery().next()) {
                evento.reply("❌ Nenhuma configuração de ticket encontrada. Use `/nyxticket configurar` primeiro.")
                        .setEphemeral(true).queue();
                return;
            }
        } catch (SQLException e) {
            evento.reply("❌ Erro interno.").setEphemeral(true).queue();
            return;
        }

        // Atualiza campos fornecidos
        StringBuilder sb = new StringBuilder("UPDATE tickets_config SET ");
        java.util.List<Object> params = new java.util.ArrayList<>();
        boolean algum = false;

        if (evento.getOption("categoria")    != null) { sb.append(algum ? ", " : "").append("categoria_id = ?");    params.add(evento.getOption("categoria").getAsChannel().getId());    algum = true; }
        if (evento.getOption("cargo_equipe") != null) { sb.append(algum ? ", " : "").append("cargo_equipe_id = ?"); params.add(evento.getOption("cargo_equipe").getAsRole().getId());     algum = true; }
        if (evento.getOption("titulo")       != null) { sb.append(algum ? ", " : "").append("titulo = ?");          params.add(evento.getOption("titulo").getAsString());               algum = true; }
        if (evento.getOption("descricao")    != null) { sb.append(algum ? ", " : "").append("descricao = ?");       params.add(evento.getOption("descricao").getAsString());            algum = true; }
        if (evento.getOption("cor")          != null) { sb.append(algum ? ", " : "").append("cor = ?");             params.add(evento.getOption("cor").getAsString());                  algum = true; }
        if (evento.getOption("emoji")        != null) { sb.append(algum ? ", " : "").append("emoji = ?");           params.add(evento.getOption("emoji").getAsString());                algum = true; }

        if (!algum) {
            evento.reply("❌ Informe ao menos um campo para editar.").setEphemeral(true).queue();
            return;
        }

        sb.append(" WHERE guild_id = ?");
        params.add(guildId);

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sb.toString())) {
            for (int i = 0; i < params.size(); i++) stmt.setObject(i + 1, params.get(i));
            stmt.executeUpdate();

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(88, 101, 242))
                    .setTitle("✅ Tickets Atualizados")
                    .setDescription("Configurações de tickets atualizadas com sucesso.")
                    .build()).setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao editar ticket: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao salvar alterações.").setEphemeral(true).queue();
        }
    }
}
