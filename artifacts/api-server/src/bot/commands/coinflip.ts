import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("coinflip")
  .setDescription("Cara ou coroa!");

export async function execute(interaction: ChatInputCommandInteraction) {
  const result = Math.random() < 0.5 ? "Cara" : "Coroa";
  const emoji = result === "Cara" ? "🪙" : "🪙";

  return interaction.reply({
    embeds: [
      new EmbedBuilder()
        .setColor(0xf1c40f)
        .setTitle(`${emoji} Cara ou Coroa`)
        .setDescription(`# ${result === "Cara" ? "👆 Cara!" : "👇 Coroa!"}`)
        .setFooter({ text: `Jogado por ${interaction.user.tag}` }),
    ],
  });
}
