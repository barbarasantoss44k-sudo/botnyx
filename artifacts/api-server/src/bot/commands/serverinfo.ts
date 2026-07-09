import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("serverinfo")
  .setDescription("Mostra informações do servidor")
  .setDMPermission(false);

export async function execute(interaction: ChatInputCommandInteraction) {
  if (!interaction.inCachedGuild()) {
    return interaction.reply({ content: "❌ Este comando só funciona em servidores.", ephemeral: true });
  }

  const guild = interaction.guild;
  await guild.fetch();

  const owner = await guild.fetchOwner();
  const channels = guild.channels.cache;
  const textChannels = channels.filter((c) => c.isTextBased()).size;
  const voiceChannels = channels.filter((c) => c.isVoiceBased()).size;

  const embed = new EmbedBuilder()
    .setColor(0x5865f2)
    .setTitle(`🏠 ${guild.name}`)
    .setThumbnail(guild.iconURL({ size: 256 }) ?? null)
    .addFields(
      { name: "🆔 ID", value: guild.id, inline: true },
      { name: "👑 Dono", value: owner.user.tag, inline: true },
      { name: "📅 Criado em", value: `<t:${Math.floor(guild.createdTimestamp / 1000)}:R>`, inline: true },
      { name: "👥 Membros", value: `${guild.memberCount}`, inline: true },
      { name: "💬 Canais de texto", value: `${textChannels}`, inline: true },
      { name: "🔊 Canais de voz", value: `${voiceChannels}`, inline: true },
      { name: "🎭 Cargos", value: `${guild.roles.cache.size}`, inline: true },
      { name: "😀 Emojis", value: `${guild.emojis.cache.size}`, inline: true },
      { name: "🔒 Verificação", value: `Nível ${guild.verificationLevel}`, inline: true },
    )
    .setFooter({ text: `Solicitado por ${interaction.user.tag}` })
    .setTimestamp();

  return interaction.reply({ embeds: [embed] });
}
