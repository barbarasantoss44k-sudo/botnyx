import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
  PermissionFlagsBits,
  TextChannel,
  ChannelType,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("clear")
  .setDescription("Apaga mensagens do canal")
  .setDefaultMemberPermissions(PermissionFlagsBits.ManageMessages)
  .setDMPermission(false)
  .addIntegerOption((opt) =>
    opt
      .setName("quantidade")
      .setDescription("Quantidade de mensagens (1-100)")
      .setRequired(true)
      .setMinValue(1)
      .setMaxValue(100),
  )
  .addUserOption((opt) =>
    opt.setName("usuário").setDescription("Apagar apenas mensagens deste usuário"),
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  if (!interaction.inCachedGuild()) {
    return interaction.reply({ content: "❌ Este comando só funciona em servidores.", ephemeral: true });
  }

  const { channel } = interaction;
  if (!channel || channel.type !== ChannelType.GuildText) {
    return interaction.reply({ content: "❌ Este comando só funciona em canais de texto.", ephemeral: true });
  }

  const textChannel = channel as TextChannel;
  const quantidade = interaction.options.getInteger("quantidade", true);
  const targetUser = interaction.options.getUser("usuário");

  await interaction.deferReply({ ephemeral: true });

  const messages = await textChannel.messages.fetch({ limit: 100 });
  let toDelete = [...messages.values()];

  if (targetUser) {
    toDelete = toDelete.filter((m) => m.author.id === targetUser.id);
  }

  toDelete = toDelete.slice(0, quantidade);

  // Discord só permite bulk delete de mensagens com menos de 14 dias
  const twoWeeksAgo = Date.now() - 14 * 24 * 60 * 60 * 1000;
  toDelete = toDelete.filter((m) => m.createdTimestamp > twoWeeksAgo);

  if (toDelete.length === 0) {
    return interaction.editReply("❌ Nenhuma mensagem elegível encontrada (máx. 14 dias).");
  }

  await textChannel.bulkDelete(toDelete, true);

  return interaction.editReply({
    embeds: [
      new EmbedBuilder()
        .setColor(0x00cc99)
        .setDescription(`✅ **${toDelete.length}** mensagem(ns) apagada(s).`),
    ],
  });
}
