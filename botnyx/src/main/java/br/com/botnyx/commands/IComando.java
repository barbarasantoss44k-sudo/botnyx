package br.com.botnyx.commands;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

/**
 * Interface que todos os slash commands do Botnyx devem implementar.
 * Garante uma estrutura padronizada para todos os comandos.
 */
public interface IComando {

    /**
     * Retorna os dados do slash command (nome, descrição, opções, subcomandos).
     * Esse objeto é registrado na API do Discord.
     */
    SlashCommandData getDados();

    /**
     * Executado quando o usuário chama este slash command.
     *
     * @param evento O evento de interação do comando slash.
     */
    void executar(SlashCommandInteractionEvent evento);
}
