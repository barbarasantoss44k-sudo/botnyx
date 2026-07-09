import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("roll")
  .setDescription("Rola um dado")
  .addStringOption((opt) =>
    opt
      .setName("dado")
      .setDescription("Formato: NdX (ex: 2d6, 1d20). Padrão: 1d6")
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  const input = interaction.options.getString("dado") ?? "1d6";
  const match = input.toLowerCase().match(/^(\d+)d(\d+)$/);

  if (!match) {
    return interaction.reply({ content: "❌ Formato inválido. Use NdX (ex: 2d6, 1d20).", ephemeral: true });
  }

  const quantidade = Math.min(parseInt(match[1]), 20);
  const lados = Math.min(parseInt(match[2]), 1000);

  if (lados < 2) {
    return interaction.reply({ content: "❌ O dado precisa ter pelo menos 2 lados.", ephemeral: true });
  }

  const resultados: number[] = [];
  for (let i = 0; i < quantidade; i++) {
    resultados.push(Math.floor(Math.random() * lados) + 1);
  }

  const total = resultados.reduce((a, b) => a + b, 0);

  return interaction.reply({
    embeds: [
      new EmbedBuilder()
        .setColor(0x9b59b6)
        .setTitle(`🎲 ${input.toUpperCase()}`)
        .addFields(
          { name: "Resultados", value: resultados.join(", "), inline: true },
          { name: "Total", value: `**${total}**`, inline: true },
        )
        .setFooter({ text: `Rolado por ${interaction.user.tag}` }),
    ],
  });
}
