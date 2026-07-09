package br.com.botnyx.commands.moderacao;

import br.com.botnyx.commands.IComando;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

import java.awt.*;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Comando /nyxlimpar — apaga mensagens do canal (máx. 100, até 14 dias de antiguidade).
 */
public class NyxLimpar implements IComando {

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxlimpar", "Apaga mensagens do canal.")
                .addOption(OptionType.INTEGER, "quantidade",
                        "Quantidade de mensagens a apagar (1–100).", true)
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MESSAGE_MANAGE))
                .setGuildOnly(true);
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        int quantidade = Math.min(100, Math.max(1,
                (int) evento.getOption("quantidade").getAsLong()));

        TextChannel canal = evento.getChannel().asTextChannel();

        evento.deferReply(true).queue(hook ->
                canal.getHistory().retrievePast(quantidade).queue(mensagens -> {
                    // Discord só permite apagar mensagens com menos de 14 dias
                    OffsetDateTime limite = OffsetDateTime.now().minusDays(14);
                    List<Message> elegiveis = mensagens.stream()
                            .filter(m -> m.getTimeCreated().isAfter(limite))
                            .collect(Collectors.toList());

                    if (elegiveis.isEmpty()) {
                        hook.sendMessage("❌ Nenhuma mensagem elegível (máx. 14 dias de antiguidade).").queue();
                        return;
                    }

                    if (elegiveis.size() == 1) {
                        elegiveis.get(0).delete().queue(ok ->
                                responder(hook, 1));
                    } else {
                        canal.deleteMessages(elegiveis).queue(ok ->
                                responder(hook, elegiveis.size()));
                    }
                })
        );
    }

    private void responder(net.dv8tion.jda.api.interactions.InteractionHook hook, int apagadas) {
        EmbedBuilder embed = new EmbedBuilder()
                .setColor(new Color(0, 204, 153))
                .setDescription("✅ **" + apagadas + "** mensagem(ns) apagada(s) com sucesso.");
        hook.sendMessageEmbeds(embed.build()).queue();
    }
}
