package br.com.botnyx.commands.config;

import br.com.botnyx.commands.IComando;
import br.com.botnyx.database.DatabaseManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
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
 * Comandos de boas-vindas:
 *   /nyxboasvindas configurar — define o canal de boas-vindas
 *   /nyxboasvindas editar     — edita título, descrição, cor, imagem, mensagem, cargo
 *
 * Esta classe também é um ListenerAdapter para processar entradas de novos membros.
 */
public class NyxBoasVindas extends ListenerAdapter implements IComando {

    private static final Logger log = LoggerFactory.getLogger(NyxBoasVindas.class);

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxboasvindas", "Configura as mensagens de boas-vindas.")
                .addSubcommands(
                        new SubcommandData("configurar", "Define o canal onde as boas-vindas serão enviadas.")
                                .addOption(OptionType.CHANNEL, "canal",
                                        "Canal de boas-vindas.", true),

                        new SubcommandData("editar", "Edita o conteúdo da mensagem de boas-vindas.")
                                .addOption(OptionType.STRING, "titulo",
                                        "Título do embed. Use {membro}, {servidor}.", false)
                                .addOption(OptionType.STRING, "descricao",
                                        "Descrição do embed. Use {membro}, {servidor}, {membros}.", false)
                                .addOption(OptionType.STRING, "cor",
                                        "Cor em hexadecimal (ex: #FF5733).", false)
                                .addOption(OptionType.STRING, "imagem",
                                        "URL da imagem a exibir no embed.", false)
                                .addOption(OptionType.STRING, "mensagem",
                                        "Mensagem de texto enviada fora do embed.", false)
                                .addOption(OptionType.ROLE, "cargo",
                                        "Cargo entregue automaticamente ao novo membro.", false)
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
        }
    }

    // ─────────────────────────────────────────────────────────────────────────

    private void configurar(SlashCommandInteractionEvent evento) {
        var canalOpt = evento.getOption("canal");
        if (canalOpt == null) return;

        var canal = canalOpt.getAsChannel();
        if (canal.getType() != ChannelType.TEXT) {
            evento.reply("❌ O canal precisa ser um canal de texto.").setEphemeral(true).queue();
            return;
        }

        String guildId  = evento.getGuild().getId();
        String canalId  = canal.getId();
        String sql = """
            INSERT INTO boas_vindas (guild_id, canal_id)
            VALUES (?, ?)
            ON CONFLICT(guild_id) DO UPDATE SET canal_id = excluded.canal_id
        """;

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            stmt.setString(2, canalId);
            stmt.executeUpdate();

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(0, 204, 100))
                    .setTitle("✅ Boas-vindas Configuradas")
                    .setDescription("Mensagens de boas-vindas serão enviadas em " + canal.getAsMention() + ".")
                    .build()).queue();

        } catch (SQLException e) {
            log.error("Erro ao configurar boas-vindas: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao salvar configuração.").setEphemeral(true).queue();
        }
    }

    private void editar(SlashCommandInteractionEvent evento) {
        String guildId = evento.getGuild().getId();

        // Verifica se já foi configurado
        String sqlSel = "SELECT canal_id FROM boas_vindas WHERE guild_id = ?";
        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement sel = conn.prepareStatement(sqlSel)) {

            sel.setString(1, guildId);
            if (!sel.executeQuery().next()) {
                evento.reply("❌ Configure primeiro o canal com `/nyxboasvindas configurar`.")
                        .setEphemeral(true).queue();
                return;
            }
        } catch (SQLException e) {
            evento.reply("❌ Erro interno.").setEphemeral(true).queue();
            return;
        }

        // Atualiza apenas os campos fornecidos
        StringBuilder sb = new StringBuilder("UPDATE boas_vindas SET ");
        java.util.List<Object> params = new java.util.ArrayList<>();
        boolean algum = false;

        var titulo    = evento.getOption("titulo");
        var descricao = evento.getOption("descricao");
        var cor       = evento.getOption("cor");
        var imagem    = evento.getOption("imagem");
        var mensagem  = evento.getOption("mensagem");
        var cargo     = evento.getOption("cargo");

        if (titulo    != null) { sb.append(algum ? ", " : "").append("titulo = ?");    params.add(titulo.getAsString());            algum = true; }
        if (descricao != null) { sb.append(algum ? ", " : "").append("descricao = ?"); params.add(descricao.getAsString());         algum = true; }
        if (cor       != null) { sb.append(algum ? ", " : "").append("cor = ?");       params.add(cor.getAsString());               algum = true; }
        if (imagem    != null) { sb.append(algum ? ", " : "").append("imagem = ?");    params.add(imagem.getAsString());            algum = true; }
        if (mensagem  != null) { sb.append(algum ? ", " : "").append("mensagem = ?");  params.add(mensagem.getAsString());          algum = true; }
        if (cargo     != null) { sb.append(algum ? ", " : "").append("cargo_id = ?");  params.add(cargo.getAsRole().getId());       algum = true; }

        if (!algum) {
            evento.reply("❌ Informe ao menos um campo para editar.").setEphemeral(true).queue();
            return;
        }

        sb.append(" WHERE guild_id = ?");
        params.add(guildId);

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sb.toString())) {

            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            stmt.executeUpdate();

            evento.replyEmbeds(new EmbedBuilder()
                    .setColor(new Color(88, 101, 242))
                    .setTitle("✅ Boas-vindas Atualizadas")
                    .setDescription("As configurações de boas-vindas foram salvas com sucesso.")
                    .build()).setEphemeral(true).queue();

        } catch (SQLException e) {
            log.error("Erro ao editar boas-vindas: {}", e.getMessage(), e);
            evento.reply("❌ Erro ao salvar alterações.").setEphemeral(true).queue();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Evento: novo membro entrou no servidor
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void onGuildMemberJoin(GuildMemberJoinEvent evento) {
        String guildId = evento.getGuild().getId();
        String sql = "SELECT * FROM boas_vindas WHERE guild_id = ?";

        try (Connection conn = DatabaseManager.conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, guildId);
            ResultSet rs = stmt.executeQuery();
            if (!rs.next()) return;

            String canalId  = rs.getString("canal_id");
            String titulo   = rs.getString("titulo");
            String desc     = rs.getString("descricao");
            String corHex   = rs.getString("cor");
            String imagem   = rs.getString("imagem");
            String msg      = rs.getString("mensagem");
            String cargoId  = rs.getString("cargo_id");

            var membro = evento.getMember();
            var guild  = evento.getGuild();
            var canal  = guild.getTextChannelById(canalId);
            if (canal == null) return;

            // Substitui variáveis na mensagem
            String nomeM    = membro.getUser().getAsTag();
            String nomeS    = guild.getName();
            String totalM   = String.valueOf(guild.getMemberCount());

            titulo = substituir(titulo, nomeM, nomeS, totalM);
            desc   = substituir(desc,   nomeM, nomeS, totalM);

            // Monta o embed
            Color cor;
            try { cor = Color.decode(corHex); } catch (Exception e) { cor = new Color(88, 101, 242); }

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(cor)
                    .setTitle(titulo)
                    .setDescription(desc)
                    .setThumbnail(membro.getUser().getEffectiveAvatarUrl())
                    .setTimestamp(java.time.Instant.now());

            if (imagem != null && !imagem.isBlank()) embed.setImage(imagem);

            // Entrega o cargo automático, se configurado
            if (cargoId != null) {
                var cargo = guild.getRoleById(cargoId);
                if (cargo != null) guild.addRoleToMember(membro, cargo).queue();
            }

            // Envia a mensagem
            if (msg != null && !msg.isBlank()) {
                canal.sendMessage(substituir(msg, nomeM, nomeS, totalM))
                        .setEmbeds(embed.build()).queue();
            } else {
                canal.sendMessageEmbeds(embed.build()).queue();
            }

        } catch (SQLException e) {
            log.error("Erro ao processar boas-vindas: {}", e.getMessage(), e);
        }
    }

    private String substituir(String texto, String membro, String servidor, String total) {
        if (texto == null) return "";
        return texto.replace("{membro}", membro)
                    .replace("{servidor}", servidor)
                    .replace("{membros}", total);
    }
}
