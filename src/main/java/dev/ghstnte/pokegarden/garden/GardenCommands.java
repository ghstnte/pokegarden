package dev.ghstnte.pokegarden.garden;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.ecology.SpeciesRuleLoader;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.Optional;

public final class GardenCommands {
    private GardenCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var inspect = Commands.literal("inspect")
                .executes(context -> inspect(context.getSource(), null));
        for (String species : SpeciesRuleLoader.SPECIES) {
            inspect.then(Commands.literal(species)
                    .executes(context -> inspect(context.getSource(), species)));
        }

        dispatcher.register(Commands.literal("pokegarden")
                .then(Commands.literal("define")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> define(context.getSource())))
                .then(inspect)
                .then(Commands.literal("rank")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("n", IntegerArgumentType.integer(0))
                                .executes(context -> rank(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "n"))))));
    }

    private static int define(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        GardenManager manager = GardenManager.get(source.getServer());
        manager.define(player.serverLevel().dimension(), player.blockPosition());
        source.sendSuccess(() -> Component.literal("Garden defined. " + describe(manager.garden())), true);
        return 1;
    }

    private static int inspect(CommandSourceStack source, String species) {
        GardenState garden = GardenManager.get(source.getServer()).garden();
        if (garden == null) {
            return undefined(source);
        }
        ServerLevel level = source.getServer().getLevel(garden.dimension());
        if (level == null) {
            source.sendFailure(Component.literal(describe(garden) + "\nGarden dimension unavailable. Cannot scan."));
            return 0;
        }

        GardenScanner.Result result = GardenScanner.scan(level, garden);
        String warning = result.complete() ? "" : "\nPartial scan. Some garden chunks are unloaded.";
        String summary = describe(garden) + warning
                + "\nMeadow tiles " + result.meadowTiles()
                + ", leafy trees " + result.leafyTrees()
                + ", sheltered branches " + result.shelteredBranches();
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
        GardenSnapshot snapshot = new GardenSnapshot(garden.rank(), result.meadowTiles(),
                result.leafyTrees(), result.complete(), Optional.empty());
        source.sendSuccess(() -> Component.literal(summary + "\n" + RuleInspection.describe(rules, snapshot)), false);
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
