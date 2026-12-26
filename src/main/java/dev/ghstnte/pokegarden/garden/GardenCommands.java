package dev.ghstnte.pokegarden.garden;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.ecology.SpeciesRuleLoader;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;
import dev.ghstnte.pokegarden.integration.CobblemonAdapter;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;

public final class GardenCommands {
    private GardenCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var inspect = Commands.literal("inspect")
                .executes(context -> inspect(context.getSource(), null));
        inspect.then(Commands.literal(SpeciesRuleLoader.SPECIES)
                .executes(context -> inspect(context.getSource(), SpeciesRuleLoader.SPECIES)));

        dispatcher.register(Commands.literal("pokegarden")
                .then(Commands.literal("define")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> define(context.getSource())))
                .then(inspect)
                .then(Commands.literal("debug")
                        .executes(context -> inspect(context.getSource(), SpeciesRuleLoader.SPECIES)))
                .then(Commands.literal("rank")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("n", IntegerArgumentType.integer(0))
                                .executes(context -> rank(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "n"))))));
    }

    private static int define(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        GardenManager manager = GardenManager.get(source.getServer());
        var previous = manager.garden();
        var id = manager.lifecycle().progress().actorId();
        if (previous != null && id != null && !previous.dimension().equals(player.serverLevel().dimension())) {
            ServerLevel oldLevel = source.getServer().getLevel(previous.dimension());
            if (oldLevel != null) {
                CobblemonAdapter.remove(oldLevel, id);
            }
        }
        manager.define(player.serverLevel().dimension(), player.blockPosition());
        source.sendSuccess(() -> Component.literal("Garden defined. " + describe(manager.garden())), true);
        return 1;
    }

    private static int inspect(CommandSourceStack source, String species) {
        GardenManager manager = GardenManager.get(source.getServer());
        GardenState garden = manager.garden();
        if (garden == null) {
            return undefined(source);
        }
        ServerLevel level = source.getServer().getLevel(garden.dimension());
        if (level == null) {
            source.sendFailure(Component.literal(describe(garden) + "\nGarden dimension unavailable. Cannot scan."));
            return 0;
        }

        var scan = GardenScanner.scan(level, garden);
        var result = scan.habitat();
        String warning = result.complete() ? "" : "\nPartial scan. Some garden chunks are unloaded or inactive. Simulation paused.";
        String summary = describe(garden) + warning
                + "\nMeadow tiles " + result.meadowTiles()
                + ", leafy trees " + result.leafyTrees()
                + ", sheltered branches " + result.branches().size();
        if (species == null) {
            source.sendSuccess(() -> Component.literal(summary), false);
            return 1;
        }

        SpeciesRules rules;
        try {
            rules = SpeciesRuleLoader.load(source.getServer().getResourceManager(), species);
        } catch (IOException | IllegalArgumentException error) {
            source.sendFailure(Component.literal(error.getMessage()));
            return 0;
        }
        var actor = manager.lifecycle().progress();
        GardenSnapshot snapshot = scan.snapshot(garden.rank(), actor);
        var entity = actor.actorId() == null ? null : level.getEntity(actor.actorId());
        String status = "\nState " + actor.state()
                + (actor.actorId() == null ? "" : ", actor " + actor.actorId())
                + (actor.visitId() == null ? "" : "\nVisit " + actor.visitId())
                + (entity == null ? "\nNo live view loaded" : "\nLive at " + entity.blockPosition().toShortString())
                + "\nMeals " + actor.meals().size() + " / " + rules.mealTarget() + ", claim "
                + (actor.branch() == null ? "none" : actor.branch().toShortString());
        if (result.complete()) {
            status += "\nEdge " + (scan.paths().edge() == null ? "blocked (clear a flat rim tile)"
                    : scan.paths().edge().toShortString());
            if (scan.paths().entrance() == null) {
                status += "\nClear an inward step at center height.";
            } else if (scan.lures().isEmpty() && actor.meals().size() < rules.mealTarget()) {
                status += "\nDrop a Leaf Cluster on ground connected to the edge.";
            }
        }
        String report = summary + status + "\n" + RuleInspection.describe(rules, snapshot);
        source.sendSuccess(() -> Component.literal(report), false);
        return 1;
    }

    private static int rank(CommandSourceStack source, int rank) {
        GardenManager manager = GardenManager.get(source.getServer());
        if (manager.garden() == null) {
            return undefined(source);
        }
        manager.setRank(rank);
        source.sendSuccess(() -> Component.literal("Garden rank set to " + rank + "."), true);
        return 1;
    }

    private static int undefined(CommandSourceStack source) {
        source.sendFailure(Component.literal("No garden defined. An operator can use /pokegarden define."));
        return 0;
    }

    private static String describe(GardenState garden) {
        return "Garden in " + garden.dimension().location() + " centered at " + garden.center().toShortString()
                + ", radius " + garden.bounds().radius() + ", rank " + garden.rank() + ".";
    }
}
