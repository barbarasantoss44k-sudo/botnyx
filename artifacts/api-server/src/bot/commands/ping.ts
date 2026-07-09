import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("ping")
  .setDescription("Mostra a latência do bot");

export async function execute(interaction: ChatInputCommandInteraction) {
  const sent = await interaction.reply({
    embeds: [
      new EmbedBuilder()
        .setColor(0x5865f2)
        .setDescription("🏓 Calculando..."),
    ],
    fetchReply: true,
  });

  const latency = sent.createdTimestamp - interaction.createdTimestamp;
  const wsLatency = interaction.client.ws.ping;

  await interaction.editReply({
    embeds: [
      new EmbedBuilder()
        .setColor(0x5865f2)
        .setTitle("🏓 Pong!")
        .addFields(
          { name: "⏱️ Latência", value: `${latency}ms`, inline: true },
          { name: "💓 WebSocket", value: `${wsLatency}ms`, inline: true },
        ),
    ],
  });
}
