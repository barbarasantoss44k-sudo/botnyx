package br.com.botnyx.commands.moderacao;

import br.com.botnyx.commands.IComando;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

import java.awt.*;

/**
 * Comando /nyxping — mostra a latência do bot.
 */
public class NyxPing implements IComando {

    @Override
    public SlashCommandData getDados() {
        return Commands.slash("nyxping", "Mostra a latência do bot.");
    }

    @Override
    public void executar(SlashCommandInteractionEvent evento) {
        long inicio = System.currentTimeMillis();

        evento.deferReply().queue(hook -> {
            long latencia = System.currentTimeMillis() - inicio;
            long ws = evento.getJDA().getGatewayPing();

            EmbedBuilder embed = new EmbedBuilder()
                    .setColor(new Color(88, 101, 242))
                    .setTitle("🏓 Pong!")
                    .addField("⏱️ Latência", latencia + "ms", true)
                    .addField("💓 WebSocket", ws + "ms", true)
                    .setFooter("Botnyx");

            hook.sendMessageEmbeds(embed.build()).queue();
        });
    }
}
