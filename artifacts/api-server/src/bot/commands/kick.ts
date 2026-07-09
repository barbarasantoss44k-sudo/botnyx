import {
  SlashCommandBuilder,
  ChatInputCommandInteraction,
  EmbedBuilder,
  PermissionFlagsBits,
  GuildMember,
} from "discord.js";

export const data = new SlashCommandBuilder()
  .setName("kick")
  .setDescription("Expulsa um membro do servidor")
  .setDefaultMemberPermissions(PermissionFlagsBits.KickMembers)
  .setDMPermission(false)
  .addUserOption((opt) =>
    opt.setName("usuário").setDescription("Usuário a ser expulso").setRequired(true),
  )
  .addStringOption((opt) =>
    opt.setName("motivo").setDescription("Motivo da expulsão"),
  );

export async function execute(interaction: ChatInputCommandInteraction) {
  if (!interaction.inCachedGuild()) {
    return interaction.reply({ content: "❌ Este comando só funciona em servidores.", ephemeral: true });
  }

  const target = interaction.options.getMember("usuário");
  const motivo = interaction.options.getString("motivo") ?? "Sem motivo informado";

  if (!(target instanceof GuildMember)) {
    return interaction.reply({ content: "❌ Usuário não encontrado no servidor.", ephemeral: true });
  }

  if (!target.kickable) {
    return interaction.reply({ content: "❌ Não consigo expulsar este usuário. Verifique se meu cargo está acima do dele.", ephemeral: true });
  }

  if (target.id === interaction.user.id) {
    return interaction.reply({ content: "❌ Você não pode se expulsar.", ephemeral: true });
  }

  await target.kick(`${interaction.user.tag}: ${motivo}`);

  return interaction.reply({
    embeds: [
      new EmbedBuilder()
        .setColor(0xff6600)
        .setTitle("👢 Usuário Expulso")
        .addFields(
          { name: "Usuário", value: `${target.user.tag}`, inline: true },
          { name: "Motivo", value: motivo, inline: true },
          { name: "Por", value: `${interaction.user.tag}`, inline: true },
        )
        .setTimestamp(),
    ],
  });
}
