import { REST, Routes } from "discord.js";
import { logger } from "../lib/logger.js";

export async function deployCommands() {
  const token = process.env["DISCORD_TOKEN"];
  const clientId = process.env["DISCORD_CLIENT_ID"];

  if (!token || !clientId) {
    logger.warn("DISCORD_TOKEN or DISCORD_CLIENT_ID not set — skipping command deployment");
    return;
  }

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

  const commandsJson = commandModules.map((m) => m.data.toJSON());

  const rest = new REST().setToken(token);

  try {
    logger.info({ count: commandsJson.length }, "Registering slash commands...");
    await rest.put(Routes.applicationCommands(clientId), { body: commandsJson });
    logger.info("Slash commands registered successfully!");
  } catch (err) {
    logger.error({ err }, "Failed to register slash commands");
  }
}
