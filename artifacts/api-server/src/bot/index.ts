import {
  Client,
  Collection,
  GatewayIntentBits,
  Partials,
  Events,
  ChatInputCommandInteraction,
  SlashCommandBuilder,
} from "discord.js";
import { logger } from "../lib/logger.js";

interface Command {
  data: SlashCommandBuilder;
  execute: (interaction: ChatInputCommandInteraction) => Promise<unknown>;
}

const client = new Client({
  intents: [
    GatewayIntentBits.Guilds,
    GatewayIntentBits.GuildMembers,
  ],
  partials: [Partials.Channel],
});

const commands = new Collection<string, Command>();

async function loadCommands() {
  const commandModules = await Promise.all([
    import("./commands/ping.js"),
    import("./commands/ban.js"),
    import("./commands/kick.js"),
    import("./commands/timeout.js"),
    import("./commands/clear.js"),
    import("./commands/userinfo.js"),
    import("./commands/serverinfo.js"),
    import("./commands/avatar.js"),
    import("./commands/8ball.js"),
    import("./commands/roll.js"),
    import("./commands/coinflip.js"),
    import("./commands/help.js"),
  ]);

  for (const mod of commandModules) {
    commands.set(mod.data.name, mod as Command);
  }

  logger.info({ count: commands.size }, "Commands loaded");
}

client.once(Events.ClientReady, (c) => {
  logger.info({ tag: c.user.tag }, "Botnyx is online!");
});

client.on(Events.InteractionCreate, async (interaction) => {
  if (!interaction.isChatInputCommand()) return;

  const command = commands.get(interaction.commandName);
  if (!command) return;

  try {
    await command.execute(interaction);
  } catch (err) {
    logger.error({ err, command: interaction.commandName }, "Command error");
    const msg = { content: "❌ Ocorreu um erro ao executar este comando.", ephemeral: true };
    if (interaction.replied || interaction.deferred) {
      await interaction.followUp(msg);
    } else {
      await interaction.reply(msg);
    }
  }
});

export async function startBot() {
  const token = process.env["DISCORD_TOKEN"];
  if (!token) {
    logger.warn("DISCORD_TOKEN not set — bot will not start");
    return;
  }

  await loadCommands();
  await client.login(token);
}
