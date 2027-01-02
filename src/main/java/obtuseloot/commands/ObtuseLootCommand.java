package obtuseloot.commands;

import obtuseloot.text.Look;
import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.genome.GenomeTrait;
import obtuseloot.abilities.AbilityFamily;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactArchetypeValidator;
import obtuseloot.artifacts.ArtifactIdentityTransition;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.memory.MemoryInfluenceResolver;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.significance.ArtifactSignificanceResolver;
import obtuseloot.names.NamePoolManager;
import obtuseloot.names.ArtifactNameResolver;

import org.bukkit.Material;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Runtime command handling for both player and console senders.
 */
public final class ObtuseLootCommand implements TabExecutor {
    private static final String PERMISSION_HELP = "obtuseloot.help";
    private static final String PERMISSION_INFO = "obtuseloot.info";
    private static final String PERMISSION_ADMIN = "obtuseloot.admin";
    private static final String PERMISSION_EDIT = "obtuseloot.edit";
    private static final String PERMISSION_COMMAND_GIVE = "obtuseloot.command.give";
    private static final String PERMISSION_COMMAND_CONVERT = "obtuseloot.command.convert";
    private static final String PERMISSION_COMMAND_REROLL = "obtuseloot.command.reroll";
    private static final String PERMISSION_COMMAND_INSPECT = "obtuseloot.command.inspect";
    private static final String PERMISSION_COMMAND_FORCE_AWAKEN = "obtuseloot.command.forceawaken";
    private static final String PERMISSION_COMMAND_FORCE_CONVERGE = "obtuseloot.command.forceconverge";
    private static final String PERMISSION_COMMAND_REPAIR_STATE = "obtuseloot.command.repairstate";
    private static final String PERMISSION_COMMAND_DEBUG_PROFILE = "obtuseloot.command.debugprofile";
    private static final String PERMISSION_COMMAND_GIVE_SPECIFIC = "obtuseloot.command.givespecific";
    private static final String PERMISSION_COMMAND_DUMP_HELD = "obtuseloot.command.dumpheld";

    private final ObtuseLoot plugin;
    private final DebugCommand debugCommand;
    private final DebugTabCompleter debugTabCompleter;

    public ObtuseLootCommand(ObtuseLoot plugin) {
        this.plugin = plugin;
        this.debugCommand = new DebugCommand(plugin);
        this.debugTabCompleter = new DebugTabCompleter();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            if (!hasPermission(sender, PERMISSION_HELP)) {
                return true;
            }

            CommandHelp.linesFor(sender, label).forEach(sender::sendMessage);
            return true;
        }

        if ("info".equalsIgnoreCase(args[0])) {
            if (!hasPermission(sender, PERMISSION_INFO)) {
                return true;
            }

            return showHeldArtifactInfo(sender);
        }

        if ("inspect".equalsIgnoreCase(args[0])) return inspectHeldArtifact(sender);
        if ("give".equalsIgnoreCase(args[0])) return handleGive(sender, label, args);
        if ("convert".equalsIgnoreCase(args[0])) return handleConvert(sender);
        if ("reroll".equalsIgnoreCase(args[0])) return handleReroll(sender);
        if ("force-awaken".equalsIgnoreCase(args[0])) return handleForceAwaken(sender);
        if ("force-converge".equalsIgnoreCase(args[0])) return handleForceConverge(sender);
        if ("repair-state".equalsIgnoreCase(args[0])) return handleRepairState(sender);
        if ("debug-profile".equalsIgnoreCase(args[0])) return handleDebugProfile(sender);
        if ("give-specific".equalsIgnoreCase(args[0])) return handleGiveSpecific(sender, label, args);
        if ("dump-held".equalsIgnoreCase(args[0])) return handleDumpHeld(sender);

        if ("refresh".equalsIgnoreCase(args[0])) {
            if (!hasPermission(sender, PERMISSION_ADMIN)) {
                return true;
            }

            Player target = resolveTarget(sender, args, label, "refresh");
            if (target == null) {
                return true;
            }

            Artifact refreshed = plugin.getArtifactItemStorage().activateHeld(target);
            if (refreshed == null) {
                sender.sendMessage("§cThe target must hold a readable artifact item.");
                return true;
            }
            plugin.getItemAbilityManager().rebuildSubscriptions(target.getUniqueId(), refreshed, refreshed.getItemReputation(), "command-refresh");
            plugin.getArtifactManager().saveItem(refreshed);
            plugin.getLoreEngine().refreshLore(target, refreshed, refreshed.getItemReputation());

            sender.sendMessage("§aRefreshed artifact profile for §f" + target.getName() + "§a: §f" + refreshed.getName());
            if (!sender.equals(target)) {
                target.sendMessage(Look.TEXT + "An administrator refreshed your held artifact.");
            }
            return true;
        }

        if ("reset".equalsIgnoreCase(args[0])) {
            if (!hasPermission(sender, PERMISSION_ADMIN)) {
                return true;
            }

            Player target = resolveTarget(sender, args, label, "reset");
            if (target == null) {
                return true;
            }

            plugin.getArtifactManager().unload(target.getUniqueId());
            plugin.getReputationManager().unload(target.getUniqueId());
            sender.sendMessage("§aSaved and unloaded artifact data for §f" + target.getName() + "§a. It loads again on next use.");
            if (!sender.equals(target)) {
                target.sendMessage(Look.TEXT + "An administrator reloaded your artifact data. Your artifacts keep their history.");
            }
            return true;
        }

        if ("reload".equalsIgnoreCase(args[0])) {
            if (!hasPermission(sender, PERMISSION_ADMIN)) {
                return true;
            }

            return ReloadAction.run(plugin, sender);
        }

        if ("ecosystem".equalsIgnoreCase(args[0])) {
            if (!hasPermission(sender, PERMISSION_INFO)) {
                return true;
            }
            if (args.length >= 2 && "environment".equalsIgnoreCase(args[1])) {
                var pressureEngine = plugin.getExperienceEvolutionEngine().pressureEngine();
                var event = pressureEngine.currentEvent();
                environmentLines(event, pressureEngine.currentModifiers()).forEach(sender::sendMessage);
                return true;
            }
            if (args.length >= 2 && "map".equalsIgnoreCase(args[1])) {
                if (args.length >= 3 && "off".equalsIgnoreCase(args[2]) && sender instanceof Player player) {
                    plugin.getEcosystemMapRenderer().stop(player);
                    sender.sendMessage("§aEcosystem map visualization disabled.");
                    return true;
                }
                // Hotspots are placed at other players' positions, so the map is an admin tool.
                if (!hasPermission(sender, PERMISSION_ADMIN)) {
                    return true;
                }
                return plugin.getEcosystemMapRenderer().handleCommand(sender, args);
            }
        }


        if ("debug".equalsIgnoreCase(args[0])) {
            String[] debugArgs = java.util.Arrays.copyOfRange(args, 1, args.length);
            return debugCommand.execute(sender, label, debugArgs);
        }

        if ("addname".equalsIgnoreCase(args[0])) {
            if (args.length < 3) {
                sender.sendMessage("§cUsage: /" + label + " addname <prefixes|suffixes> <value>");
                return true;
            }

            return handleNameEdit(sender, true, args[1], joinFrom(args, 2));
        }

        if ("removename".equalsIgnoreCase(args[0])) {
            if (args.length < 3) {
                sender.sendMessage("§cUsage: /" + label + " removename <prefixes|suffixes> <value>");
                return true;
            }

            return handleNameEdit(sender, false, args[1], joinFrom(args, 2));
        }

        sender.sendMessage("§cUnknown subcommand. Try /" + label + " help");
        return true;
    }

    private boolean handleNameEdit(CommandSender sender, boolean add, String pool, String value) {
        String normalizedPool = NamePoolManager.normalizePool(pool);
        if (normalizedPool == null) {
            sender.sendMessage("§cUnknown pool '" + pool + "'. Valid pools: prefixes, suffixes.");
            return true;
        }

        if (!hasEditPermission(sender, normalizedPool)) {
            return true;
        }

        try {
            if (add) {
                if (!NamePoolManager.addName(normalizedPool, value)) {
                    sender.sendMessage("§eNo change made. Entry may already exist or input was invalid.");
                    return true;
                }
                sender.sendMessage("§aAdded '§f" + value.trim() + "§a' to §f" + normalizedPool + "§a.");
            } else {
                if (!NamePoolManager.removeName(normalizedPool, value)) {
                    sender.sendMessage("§eNo change made. Entry may not exist, input was invalid, or removal would empty the pool.");
                    return true;
                }
                sender.sendMessage("§aRemoved '§f" + value.trim() + "§a' from §f" + normalizedPool + "§a.");
            }
        } catch (IOException exception) {
            sender.sendMessage("§cFailed to persist name pool update: " + exception.getMessage());
        }

        return true;
    }

    private boolean hasEditPermission(CommandSender sender, String pool) {
        String scopedPermission = PERMISSION_EDIT + "." + pool;
        if (sender.hasPermission(PERMISSION_EDIT) || sender.hasPermission(scopedPermission)) {
            return true;
        }

        sender.sendMessage("§cYou do not have permission: " + scopedPermission);
        return false;
    }

    private String joinFrom(String[] values, int start) {
        StringBuilder builder = new StringBuilder();
        for (int index = start; index < values.length; index++) {
            if (index > start) {
                builder.append(' ');
            }
            builder.append(values[index]);
        }
        return builder.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> candidates = new ArrayList<>();
            addIfPermitted(sender, candidates, "help", PERMISSION_HELP);
            addIfPermitted(sender, candidates, "info", PERMISSION_INFO);
            addIfPermitted(sender, candidates, "give", PERMISSION_COMMAND_GIVE);
            addIfPermitted(sender, candidates, "convert", PERMISSION_COMMAND_CONVERT);
            addIfPermitted(sender, candidates, "reroll", PERMISSION_COMMAND_REROLL);
            addIfPermitted(sender, candidates, "inspect", PERMISSION_COMMAND_INSPECT);
            addIfPermitted(sender, candidates, "force-awaken", PERMISSION_COMMAND_FORCE_AWAKEN);
            addIfPermitted(sender, candidates, "force-converge", PERMISSION_COMMAND_FORCE_CONVERGE);
            addIfPermitted(sender, candidates, "repair-state", PERMISSION_COMMAND_REPAIR_STATE);
            addIfPermitted(sender, candidates, "debug-profile", PERMISSION_COMMAND_DEBUG_PROFILE);
            addIfPermitted(sender, candidates, "give-specific", PERMISSION_COMMAND_GIVE_SPECIFIC);
            addIfPermitted(sender, candidates, "dump-held", PERMISSION_COMMAND_DUMP_HELD);
            addIfPermitted(sender, candidates, "refresh", PERMISSION_ADMIN);
            addIfPermitted(sender, candidates, "reset", PERMISSION_ADMIN);
            addIfPermitted(sender, candidates, "reload", PERMISSION_ADMIN);
            addIfPermitted(sender, candidates, "ecosystem", PERMISSION_INFO);
            if (DebugCommand.canUseDebug(sender)) {
                candidates.add("debug");
            }
            if (hasAnyEditPermission(sender)) {
                candidates.add("addname");
                candidates.add("removename");
            }
            return filterByPrefix(candidates, args[0]);
        }

        if (args.length == 2 && isPlayerTargetCommand(args[0])) {
            if ((("give".equalsIgnoreCase(args[0]) && !sender.hasPermission(PERMISSION_COMMAND_GIVE))
                    || ("give-specific".equalsIgnoreCase(args[0]) && !sender.hasPermission(PERMISSION_COMMAND_GIVE_SPECIFIC))
                    || (("refresh".equalsIgnoreCase(args[0]) || "reset".equalsIgnoreCase(args[0]))
                    && !sender.hasPermission(PERMISSION_ADMIN)))) {
                return List.of();
            }

            List<String> names = new ArrayList<>();
            for (Player player : sender.getServer().getOnlinePlayers()) {
                names.add(player.getName());
            }
            return filterByPrefix(names, args[1]);
        }

        if (args.length == 2 && ("addname".equalsIgnoreCase(args[0]) || "removename".equalsIgnoreCase(args[0]))) {
            List<String> editablePools = new ArrayList<>();
            for (String pool : NamePoolManager.allPoolNames()) {
                if (sender.hasPermission(PERMISSION_EDIT + "." + pool) || sender.hasPermission(PERMISSION_EDIT)) {
                    editablePools.add(pool);
                }
            }
            return filterByPrefix(editablePools, args[1]);
        }

        if (args.length == 2 && "ecosystem".equalsIgnoreCase(args[0])) {
            List<String> ecosystemSubs = new ArrayList<>(List.of("health", "environment"));
            if (sender.hasPermission(PERMISSION_ADMIN)) {
                ecosystemSubs.add("dump");
                ecosystemSubs.add("map");
                ecosystemSubs.add("reset-metrics");
            }
            return filterByPrefix(ecosystemSubs, args[1]);
        }

        if (args.length == 3 && "ecosystem".equalsIgnoreCase(args[0]) && "map".equalsIgnoreCase(args[1])) {
            if (!sender.hasPermission(PERMISSION_ADMIN)) {
                return filterByPrefix(List.of("off"), args[2]);
            }
            return filterByPrefix(List.of("lineage", "genome", "species", "off"), args[2]);
        }

        if (args.length == 3 && "give-specific".equalsIgnoreCase(args[0])) {
            List<String> constrainedTypes = new ArrayList<>(EquipmentArchetype.allIds());
            for (AbilityFamily family : AbilityFamily.values()) {
                constrainedTypes.add(family.name().toLowerCase(java.util.Locale.ROOT));
            }
            return filterByPrefix(constrainedTypes, args[2]);
        }

        if (args.length == 4 && "ecosystem".equalsIgnoreCase(args[0]) && "map".equalsIgnoreCase(args[1])
                && "genome".equalsIgnoreCase(args[2])) {
            List<String> traits = new ArrayList<>();
            for (var trait : obtuseloot.abilities.genome.GenomeTrait.values()) {
                traits.add(trait.name().toLowerCase(java.util.Locale.ROOT));
            }
            return filterByPrefix(traits, args[3]);
        }

        if (args.length >= 1 && "debug".equalsIgnoreCase(args[0])) {
            return debugTabCompleter.complete(sender, args);
        }

        if (args.length >= 3 && "removename".equalsIgnoreCase(args[0])) {
            String pool = NamePoolManager.normalizePool(args[1]);
            if (pool == null || !hasAnyEditPermission(sender)
                    || (!sender.hasPermission(PERMISSION_EDIT) && !sender.hasPermission(PERMISSION_EDIT + "." + pool))) {
                return List.of();
            }

            // A name may have several words: match all of them, and offer what follows those already typed.
            String typed = joinFrom(args, 2);
            int done = typed.lastIndexOf(' ') + 1;
            return NamePoolManager.getPool(pool).stream().filter(name -> name.regionMatches(true, 0, typed, 0, typed.length()))
                    .map(name -> name.substring(done)).toList();
        }

        return List.of();
    }

    private boolean hasAnyEditPermission(CommandSender sender) {
        if (sender.hasPermission(PERMISSION_EDIT)) {
            return true;
        }

        for (String pool : NamePoolManager.allPoolNames()) {
            if (sender.hasPermission(PERMISSION_EDIT + "." + pool)) {
                return true;
            }
        }

        return false;
    }

    private boolean isPlayerTargetCommand(String subcommand) {
        return "give".equalsIgnoreCase(subcommand)
                || "give-specific".equalsIgnoreCase(subcommand)
                || "refresh".equalsIgnoreCase(subcommand)
                || "reset".equalsIgnoreCase(subcommand);
    }

    private boolean handleGive(CommandSender sender, String label, String[] args) {
        if (!hasPermission(sender, PERMISSION_COMMAND_GIVE)) {
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /" + label + " give <player>");
            return true;
        }
        Player target = sender.getServer().getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("§cInvalid player: " + args[1]);
            return true;
        }
        try {
            var archetype = EquipmentArchetype.fromId(obtuseloot.artifacts.ArtifactGenerator.resolveCategory(plugin.getArtifactManager().rollSeed()));
            Artifact artifact = plugin.getLocalEcosystem().createEquipment(target.getUniqueId(), archetype,
                    obtuseloot.ecology.WorldPosition.from(target.getLocation()));
            deliverGeneratedArtifact(sender, target, artifact);
            return true;
        } catch (RuntimeException ex) {
            plugin.getLogger().severe("[Command] /obtuseloot give failed for " + args[1] + ": " + ex.getMessage());
            sender.sendMessage("§cArtifact generation failed. Check server logs.");
            return true;
        }
    }

    private boolean handleConvert(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_CONVERT)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot convert");
        if (player == null) return true;
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held == null || held.getType() == Material.AIR) {
            sender.sendMessage("§cHold an equipment item first.");
            return true;
        }
        if (plugin.getArtifactItemStorage().isArtifactItem(held)) {
            sender.sendMessage("§cHeld item is already an artifact.");
            return true;
        }
        EquipmentArchetype archetype = resolveEquipmentArchetype(held);
        if (archetype == null) {
            sender.sendMessage("§cHeld item is not valid equipment (weapon/tool/armor).");
            return true;
        }
        Artifact replacement = plugin.getLocalEcosystem().createEquipment(player.getUniqueId(), archetype,
                obtuseloot.ecology.WorldPosition.from(player.getLocation()));
        finalizeIdentityReplacement(player, null, replacement, "command-convert");
        sender.sendMessage("§aConverted held item into artifact identity: §f" + replacement.getDisplayName());
        return true;
    }

    private boolean handleReroll(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_REROLL)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot reroll");
        if (player == null) return true;
        ItemStack held = player.getInventory().getItemInMainHand();
        Artifact current = resolveHeldArtifact(player, held, true);
        if (current == null) return true;
        EquipmentArchetype archetype = ArtifactArchetypeValidator.requireValid(current, "command-reroll");
        Artifact replacement = plugin.getArtifactManager().recreateWithArchetype(
                player.getUniqueId(), archetype, "command-reroll:" + archetype.id());
        finalizeIdentityReplacement(player, current, replacement, "command-reroll");
        sender.sendMessage("§aRerolled artifact identity: §f" + replacement.getDisplayName());
        return true;
    }

    /** One season lasts one Minecraft day of game time. */
    static List<String> environmentLines(obtuseloot.ecosystem.EnvironmentalEvent event, java.util.Map<GenomeTrait, Double> modifiers) {
        int days = event.remainingSeasons();
        List<String> lines = new java.util.ArrayList<>();
        lines.add(Look.NAMED + "Environment: §f" + obtuseloot.text.ReadableNames.title(event.name())
                + " §7(" + days + (days == 1 ? " more Minecraft day)" : " more Minecraft days)"));
        for (boolean favored : new boolean[]{true, false}) {
            String traits = modifiers.entrySet().stream()
                    .filter(e -> favored ? e.getValue() > 1.0D : e.getValue() < 1.0D)
                    .sorted(java.util.Comparator.comparingDouble(e -> -Math.abs(e.getValue() - 1.0D)))
                    .map(e -> obtuseloot.text.ReadableNames.words(e.getKey().name())
                            + String.format(java.util.Locale.ROOT, " %+d%%", Math.round((e.getValue() - 1.0D) * 100.0D)))
                    .collect(java.util.stream.Collectors.joining(", "));
            if (!traits.isEmpty()) {
                lines.add((favored ? "§7Favors: §a" : "§7Holds back: §c") + traits);
            }
        }
        return lines;
    }

    /** Ordinary equipment never turns into an artifact by itself, so a new player needs to know where artifacts come from. */
    static final List<String> ABOUT = List.of(Look.VALUE + "Artifacts are equipment that evolves from how you use it.",
            "§7Equipment from generated chests and trial vaults is an artifact. So is what monsters come with and drop, and what you enchant at a table.");

    /** What any player may see about the artifact in their hand: its name, story and abilities. */
    private boolean showHeldArtifactInfo(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            ABOUT.forEach(sender::sendMessage);
            return true;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!plugin.getArtifactItemStorage().isArtifactItem(held)) {
            ABOUT.forEach(sender::sendMessage);
            sender.sendMessage("§7Hold an artifact to see what it can do.");
            return true;
        }
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        if (artifact == null) {
            sender.sendMessage(plugin.getEquipmentAbilities().holdsDormantCopy(player)
                    ? obtuseloot.equipment.EquipmentAbilityService.dormantMessage("§7This copy")
                    : "§cThis artifact can't be read right now. Try again shortly.");
            return true;
        }
        ArtifactReputation reputation = artifact.getItemReputation();
        // The item's own text dates from its last change; bring it up to date with what is printed here.
        plugin.getArtifactItemStorage().refreshCarried(player.getUniqueId(), artifact);
        sender.sendMessage(obtuseloot.artifacts.ArtifactPresentation.name(artifact));
        List<String> narrative = plugin.getLoreEngine().buildLoreLines(artifact, reputation);
        var abilities = plugin.getItemAbilityManager().profileFor(artifact, reputation).abilities();
        for (String line : obtuseloot.artifacts.ArtifactPresentation.loreLines(narrative, abilities,
                plugin.getItemAbilityManager().registry()::playerHint)) {
            if (!line.isEmpty()) {
                sender.sendMessage(line);
            }
        }
        return true;
    }

    private boolean inspectHeldArtifact(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_INSPECT)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot inspect");
        if (player == null) return true;
        Artifact artifact = resolveHeldArtifact(player, player.getInventory().getItemInMainHand(), true);
        if (artifact == null) return true;
        ArtifactSignificanceResolver significanceResolver = new ArtifactSignificanceResolver();
        sender.sendMessage(Look.NAMED + "=== Held Artifact ===");
        sender.sendMessage("§7name=§f" + artifact.getDisplayName());
        sender.sendMessage("§7archetype=§f" + artifact.getArchetypePath() + " §7item=§f" + artifact.getItemCategory());
        sender.sendMessage("§7namingSeed=§f" + artifact.getNaming().getNamingSeed() + " §7lineage=§f" + artifact.getLatentLineage());
        sender.sendMessage("§7awakening=§f" + artifact.getAwakeningPath() + " §7convergence=§f" + artifact.getConvergencePath());
        sender.sendMessage("§7identityBirthTimestamp=§f" + artifact.getIdentityBirthTimestamp());
        sender.sendMessage("§7persistenceOriginTimestamp=§f" + artifact.getPersistenceOriginTimestamp());
        sender.sendMessage("§7significance=§f" + significanceResolver.resolve(artifact).format());
        sender.sendMessage("§7profile=§f" + artifact.getLastRegulatoryProfile() + " §7trigger=§f" + artifact.getLastTriggerProfile());
        sender.sendMessage("§7posture=§f" + artifact.getDriftAlignment() + " §7instability=§f" + artifact.getCurrentInstabilityState());
        return true;
    }

    private boolean handleForceAwaken(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_FORCE_AWAKEN)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot force-awaken");
        if (player == null) return true;
        Artifact current = resolveHeldArtifact(player, player.getInventory().getItemInMainHand(), true);
        if (current == null) return true;
        if (!"dormant".equalsIgnoreCase(current.getAwakeningPath())) {
            sender.sendMessage("§cHeld artifact is already awakened.");
            return true;
        }
        ArtifactReputation rep = plugin.getReputationManager().get(player.getUniqueId());
        ArtifactIdentityTransition transition = plugin.getAwakeningEngine().forceAwakening(player, current, rep);
        if (transition == null) {
            sender.sendMessage("§cNo valid awakening path for held artifact.");
            return true;
        }
        Artifact replacement = plugin.getArtifactManager().replaceIdentity(player.getUniqueId(), transition);
        finalizeIdentityReplacement(player, current, replacement, "command-force-awaken");
        plugin.getArtifactUsageTracker().trackAwakening(replacement);
        sender.sendMessage("§aAwakening forced: §f" + obtuseloot.text.ReadableNames.title(replacement.getAwakeningPath()));
        return true;
    }

    private boolean handleForceConverge(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_FORCE_CONVERGE)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot force-converge");
        if (player == null) return true;
        Artifact current = resolveHeldArtifact(player, player.getInventory().getItemInMainHand(), true);
        if (current == null) return true;
        ArtifactReputation reputation = plugin.getReputationManager().get(player.getUniqueId());
        ArtifactIdentityTransition transition = plugin.getConvergenceEngine().evaluate(player, current, reputation);
        if (transition == null) {
            sender.sendMessage("§cConvergence rejected: no valid/non-no-op convergence path for held artifact.");
            return true;
        }
        Artifact replacement = transition.replacement();
        if (replacement == current || replacement.getArtifactSeed() == current.getArtifactSeed()) {
            throw new IllegalStateException("Force convergence must produce a replacement identity.");
        }
        if ("none".equalsIgnoreCase(replacement.getConvergencePath())
                || "none".equalsIgnoreCase(replacement.getConvergenceVariantId())
                || "none".equalsIgnoreCase(replacement.getConvergenceIdentityShape())
                || "none".equalsIgnoreCase(replacement.getConvergenceLineageTrace())
                || "none".equalsIgnoreCase(replacement.getConvergenceExpressionTrace())
                || "none".equalsIgnoreCase(replacement.getConvergenceMemorySignature())) {
            throw new IllegalStateException("Force convergence replacement missing required convergence metadata.");
        }
        plugin.getArtifactManager().replaceIdentity(player.getUniqueId(), transition);
        finalizeIdentityReplacement(player, current, replacement, "command-force-converge");
        plugin.getArtifactUsageTracker().trackConvergenceParticipation(replacement);
        sender.sendMessage("§aConvergence forced: §f" + obtuseloot.text.ReadableNames.title(replacement.getConvergencePath()));
        return true;
    }

    private boolean handleRepairState(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_REPAIR_STATE)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot repair-state");
        if (player == null) return true;
        Artifact artifact = resolveHeldArtifact(player, player.getInventory().getItemInMainHand(), true);
        if (artifact == null) return true;
        ArtifactArchetypeValidator.requireValid(artifact, "command-repair-state");
        ArtifactReputation reputation = plugin.getReputationManager().get(player.getUniqueId());
        artifact.setNaming(ArtifactNameResolver.initialize(artifact));
        plugin.getLineageRegistry().assignLineage(artifact);
        plugin.getItemAbilityManager().profileFor(artifact, reputation);
        plugin.getItemAbilityManager().rebuildSubscriptions(player.getUniqueId(), artifact, reputation, "command-repair-state");
        plugin.getLoreEngine().refreshLore(player, artifact, reputation);
        player.getInventory().setItemInMainHand(renderArtifactItem(artifact, reputation, player.getInventory().getItemInMainHand()));
        plugin.getArtifactManager().markDirty(player.getUniqueId());
        plugin.getArtifactManager().save(player.getUniqueId());
        plugin.getReputationManager().save(player.getUniqueId());
        sender.sendMessage("§aRebuilt held artifact derived state (lore, naming, projections) without identity mutation.");
        return true;
    }

    private boolean handleDebugProfile(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_DEBUG_PROFILE)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot debug-profile");
        if (player == null) return true;
        Artifact artifact = resolveHeldArtifact(player, player.getInventory().getItemInMainHand(), true);
        if (artifact == null) return true;
        ArtifactReputation reputation = plugin.getReputationManager().get(player.getUniqueId());
        var memoryProfile = new MemoryInfluenceResolver().profileFor(artifact.getMemory());
        var significance = new ArtifactSignificanceResolver().resolve(artifact);
        sender.sendMessage(Look.NAMED + "=== Artifact Debug Profile ===");
        sender.sendMessage("§7identity: §fname=" + artifact.getDisplayName()
                + " §7storage=§f" + artifact.getArtifactStorageKey()
                + " §7shape=§f" + artifact.getConvergenceIdentityShape());
        sender.sendMessage("§7lineage trace: §flatent=" + artifact.getLatentLineage()
                + " §7conv=" + artifact.getConvergenceLineageTrace()
                + " §7species=" + artifact.getSpeciesId());
        sender.sendMessage("§7awakening/convergence: §f" + artifact.getAwakeningPath()
                + " §7/ §f" + artifact.getConvergencePath()
                + " §7variant=§f" + artifact.getConvergenceVariantId());
        sender.sendMessage("§7memory signature: §f" + artifact.getConvergenceMemorySignature()
                + " §7pressure=§f" + memoryProfile.pressure()
                + " §7snapshot=§f" + artifact.getMemory().snapshot());
        sender.sendMessage("§7state/posture: §fdrift=" + artifact.getDriftAlignment()
                + " §7instability=§f" + artifact.getCurrentInstabilityState()
                + " §7evolution=§f" + artifact.getEvolutionPath());
        sender.sendMessage("§7significance inputs: §fhistory=" + artifact.getHistoryScore()
                + " §7repTotal=§f" + reputation.getTotalScore()
                + " §7resolved=§f" + significance.format());
        return true;
    }

    private boolean handleGiveSpecific(CommandSender sender, String label, String[] args) {
        if (!hasPermission(sender, PERMISSION_COMMAND_GIVE_SPECIFIC)) {
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage("§cUsage: /" + label + " give-specific <player> <archetype|family>");
            return true;
        }
        Player target = sender.getServer().getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("§cInvalid player: " + args[1]);
            return true;
        }
        String selector = args[2].toLowerCase(java.util.Locale.ROOT);
        EquipmentArchetype constrainedArchetype = resolveConstrainedArchetype(selector, target.getUniqueId());
        if (constrainedArchetype == null) {
            sender.sendMessage("§cInvalid type '" + args[2] + "'. Use a valid equipment archetype id or family "
                    + java.util.Arrays.stream(AbilityFamily.values()).map(v -> v.name().toLowerCase(java.util.Locale.ROOT)).toList());
            return true;
        }
        Artifact artifact = plugin.getLocalEcosystem().createEquipment(target.getUniqueId(), constrainedArchetype,
                obtuseloot.ecology.WorldPosition.from(target.getLocation()));
        deliverGeneratedArtifact(sender, target, artifact);
        return true;
    }

    private boolean handleDumpHeld(CommandSender sender) {
        if (!hasPermission(sender, PERMISSION_COMMAND_DUMP_HELD)) {
            return true;
        }
        Player player = requirePlayer(sender, "/obtuseloot dump-held");
        if (player == null) return true;
        Artifact artifact = resolveHeldArtifact(player, player.getInventory().getItemInMainHand(), true);
        if (artifact == null) return true;
        String snapshot = "artifact_snapshot{owner=" + player.getUniqueId()
                + ", storageKey=" + artifact.getArtifactStorageKey()
                + ", name=" + artifact.getDisplayName()
                + ", item=" + artifact.getItemCategory()
                + ", archetypePath=" + artifact.getArchetypePath()
                + ", evolutionPath=" + artifact.getEvolutionPath()
                + ", awakeningPath=" + artifact.getAwakeningPath()
                + ", convergencePath=" + artifact.getConvergencePath()
                + ", lineage=" + artifact.getLatentLineage()
                + ", convergenceLineageTrace=" + artifact.getConvergenceLineageTrace()
                + ", identityBirthTimestamp=" + artifact.getIdentityBirthTimestamp()
                + ", persistenceOriginTimestamp=" + artifact.getPersistenceOriginTimestamp()
                + ", lastDriftTimestamp=" + artifact.getLastDriftTimestamp()
                + '}';
        plugin.getLogger().info("[Command] /obtuseloot dump-held " + snapshot);
        sender.sendMessage("§aStructured held artifact snapshot logged.");
        return true;
    }

    private void finalizeIdentityReplacement(Player player, Artifact previous, Artifact replacement, String reason) {
        if (obtuseloot.artifacts.ArtifactStorageKeys.isItem(replacement.getArtifactStorageKey())) {
            plugin.getEngineScheduler().flushEvolution(player.getUniqueId());
            plugin.getArtifactManager().activateItem(player.getUniqueId(), replacement);
            plugin.getReputationManager().bindItem(player.getUniqueId(), replacement);
        }
        ArtifactReputation reputation = plugin.getReputationManager().get(player.getUniqueId());
        if (previous != null) {
            plugin.getArtifactUsageTracker().transitionIdentity(previous, replacement);
            plugin.getLineageRegistry().recordIdentityTransition(previous, replacement, reason, replacement.getConvergencePath());
        } else {
            plugin.getLineageRegistry().assignLineage(replacement);
        }
        plugin.getItemAbilityManager().rebuildSubscriptions(player.getUniqueId(), replacement, reputation, reason);
        plugin.getLoreEngine().refreshLore(player, replacement, reputation);
        player.getInventory().setItemInMainHand(renderArtifactItem(replacement, reputation,
                player.getInventory().getItemInMainHand()));
        plugin.getArtifactManager().markDirty(player.getUniqueId());
        plugin.getArtifactManager().save(player.getUniqueId());
        plugin.getReputationManager().save(player.getUniqueId());
    }

    private Artifact resolveHeldArtifact(Player player, ItemStack held, boolean notify) {
        if (held == null || held.getType() == Material.AIR) {
            if (notify) player.sendMessage("§cHold an artifact item first.");
            return null;
        }
        if (!plugin.getArtifactItemStorage().isArtifactItem(held)) {
            if (notify) player.sendMessage("§cHeld item is not an artifact.");
            return null;
        }
        Artifact artifact = plugin.getArtifactItemStorage().activateHeld(player);
        if (artifact == null) {
            if (plugin.getEquipmentAbilities().holdsDormantCopy(player)) {
                if (notify) player.sendMessage(obtuseloot.equipment.EquipmentAbilityService.dormantMessage("§7This copy"));
                return null;
            }
            if (notify) player.sendMessage("§cThis artifact can't be read right now. Try again shortly.");
            return null;
        }
        return artifact;
    }

    private EquipmentArchetype resolveEquipmentArchetype(ItemStack item) {
        if (item == null || item.getType() == null) return null;
        String id = item.getType().name().toLowerCase(java.util.Locale.ROOT);
        if (!EquipmentArchetype.isEquipment(id)) return null;
        return EquipmentArchetype.fromId(id);
    }

    private ItemStack renderArtifactItem(Artifact artifact, ArtifactReputation reputation) {
        return renderArtifactItem(artifact, reputation, null);
    }

    /** Re-rendering a held item keeps its material (e.g. after a smithing upgrade); new items take the category's. */
    private ItemStack renderArtifactItem(Artifact artifact, ArtifactReputation reputation, ItemStack original) {
        if (original != null && original.getType() != Material.AIR) {
            ItemStack item = original.clone();
            plugin.getArtifactItemStorage().stampIdentity(item, artifact);
            return item;
        }
        Material material = Material.matchMaterial(artifact.getItemCategory().toUpperCase(java.util.Locale.ROOT));
        if (material == null || material == Material.AIR) {
            throw new IllegalStateException("Unable to render artifact item for category " + artifact.getItemCategory());
        }
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() == null) {
            throw new IllegalStateException("Unable to render item meta for " + material);
        }
        plugin.getArtifactItemStorage().stampIdentity(item, artifact);
        return item;
    }

    private void deliverGeneratedArtifact(CommandSender sender, Player target, Artifact artifact) {
        ArtifactReputation reputation = artifact.getItemReputation();
        plugin.getItemAbilityManager().profileFor(artifact, reputation);
        plugin.getArtifactManager().saveItem(artifact);
        ItemStack item = renderArtifactItem(artifact, reputation);
        var leftovers = target.getInventory().addItem(item);
        if (!leftovers.isEmpty()) {
            leftovers.values().forEach(drop -> target.getWorld().dropItemNaturally(target.getLocation(), drop));
            sender.sendMessage("§eInventory full. Artifact dropped at " + target.getName() + "'s feet.");
            target.sendMessage("§eYour inventory was full; artifact dropped at your feet.");
            return;
        }
        sender.sendMessage("§aGave artifact to " + target.getName() + ": §f" + artifact.getDisplayName()
                + " §7(" + artifact.getItemCategory() + ")");
    }

    private EquipmentArchetype resolveConstrainedArchetype(String selector, java.util.UUID ownerId) {
        if (EquipmentArchetype.isEquipment(selector)) {
            return EquipmentArchetype.fromId(selector);
        }
        AbilityFamily family;
        try {
            family = AbilityFamily.valueOf(selector.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
        List<EquipmentArchetype> choices = archetypesForFamily(family);
        if (choices.isEmpty()) {
            throw new IllegalStateException("No constrained archetypes configured for family " + family.name().toLowerCase(java.util.Locale.ROOT));
        }
        long seed = plugin.getArtifactManager().rollSeed() ^ ownerId.getMostSignificantBits() ^ ownerId.getLeastSignificantBits();
        int index = (int) Math.floorMod(seed, choices.size());
        return choices.get(index);
    }

    static List<EquipmentArchetype> archetypesForFamily(AbilityFamily family) {
        return switch (family) {
            case PRECISION -> List.of(EquipmentArchetype.BOW, EquipmentArchetype.CROSSBOW, EquipmentArchetype.TRIDENT);
            case BRUTALITY -> List.of(EquipmentArchetype.NETHERITE_AXE, EquipmentArchetype.NETHERITE_SWORD, EquipmentArchetype.DIAMOND_AXE);
            case SURVIVAL -> List.of(EquipmentArchetype.NETHERITE_CHESTPLATE, EquipmentArchetype.TURTLE_HELMET, EquipmentArchetype.NETHERITE_HELMET);
            case MOBILITY -> List.of(EquipmentArchetype.ELYTRA, EquipmentArchetype.NETHERITE_BOOTS, EquipmentArchetype.DIAMOND_BOOTS);
            case CHAOS -> List.of(EquipmentArchetype.TRIDENT, EquipmentArchetype.GOLDEN_SWORD, EquipmentArchetype.GOLDEN_AXE);
            case CONSISTENCY -> List.of(EquipmentArchetype.NETHERITE_HELMET, EquipmentArchetype.NETHERITE_CHESTPLATE, EquipmentArchetype.NETHERITE_LEGGINGS);
        };
    }

    private Player requirePlayer(CommandSender sender, String usage) {
        if (sender instanceof Player player) {
            return player;
        }
        if (sender instanceof BlockCommandSender || !(sender instanceof Player)) {
            sender.sendMessage("§cPlayer-only command. Usage: " + usage);
        }
        return null;
    }

    private Player resolveTarget(CommandSender sender, String[] args, String label, String subcommand) {
        if (args.length >= 2) {
            Player target = sender.getServer().getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage("§cPlayer not found: " + args[1]);
                return null;
            }
            return target;
        }

        if (sender instanceof Player player) {
            return player;
        }

        sender.sendMessage("§cConsole must provide a player: /" + label + " " + subcommand + " <player>");
        return null;
    }

    private void addIfPermitted(CommandSender sender, List<String> candidates, String value, String permission) {
        if (sender.hasPermission(permission)) {
            candidates.add(value);
        }
    }

    private List<String> filterByPrefix(List<String> candidates, String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return candidates;
        }

        String lowered = prefix.toLowerCase(java.util.Locale.ROOT);
        List<String> filtered = new ArrayList<>();
        for (String candidate : candidates) {
            if (candidate.toLowerCase(java.util.Locale.ROOT).startsWith(lowered)) {
                filtered.add(candidate);
            }
        }
        return filtered;
    }

    private boolean hasPermission(CommandSender sender, String permission) {
        if (!sender.hasPermission(permission)) {
            sender.sendMessage("§cYou do not have permission: " + permission);
            return false;
        }

        return true;
    }
}
