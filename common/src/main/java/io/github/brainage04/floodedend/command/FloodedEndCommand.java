package io.github.brainage04.floodedend.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.github.brainage04.floodedend.EndOcean;
import io.github.brainage04.floodedend.EndOceanPreset;
import java.io.IOException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class FloodedEndCommand {
    public static final String COMMAND_NAME = "floodedend";
    private static final String DIMENSION = "dimension";
    private static final SimpleCommandExceptionType END_NOT_LOADED =
            new SimpleCommandExceptionType(Component.literal("The End is not loaded."));

    private FloodedEndCommand() {}

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal(COMMAND_NAME)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(statusCommand())
                        .then(presetCommand())
                        .then(probeCommand()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> statusCommand() {
        return Commands.literal("status")
                .executes(context -> status(context, end(context)))
                .then(
                        Commands.argument(DIMENSION, DimensionArgument.dimension())
                                .executes(context -> status(context, dimension(context))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> presetCommand() {
        return Commands.literal("preset")
                .then(Commands.literal("list").executes(FloodedEndCommand::listPresets))
                .then(
                        Commands.literal("apply")
                                .then(
                                        Commands.argument("preset", StringArgumentType.word())
                                                .suggests(
                                                        (context, builder) ->
                                                                SharedSuggestionProvider.suggest(
                                                                        presetIds(), builder))
                                                .executes(FloodedEndCommand::applyPreset)))
                .then(Commands.literal("clear").executes(FloodedEndCommand::clearPreset));
    }

    /**
     * Without coordinates, probes where the source stands, in its own dimension. With coordinates,
     * probes the End unless a dimension is given.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> probeCommand() {
        return Commands.literal("probe")
                .executes(
                        context ->
                                probe(
                                        context,
                                        context.getSource().getLevel(),
                                        BlockPos.containing(context.getSource().getPosition())))
                .then(
                        Commands.argument("x", IntegerArgumentType.integer())
                                .then(
                                        Commands.argument("z", IntegerArgumentType.integer())
                                                .executes(
                                                        context ->
                                                                probe(
                                                                        context,
                                                                        end(context),
                                                                        coordinates(context)))
                                                .then(
                                                        Commands.argument(
                                                                        DIMENSION,
                                                                        DimensionArgument
                                                                                .dimension())
                                                                .executes(
                                                                        context ->
                                                                                probe(
                                                                                        context,
                                                                                        dimension(
                                                                                                context),
                                                                                        coordinates(
                                                                                                context))))));
    }

    private static ServerLevel end(final CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerLevel end = context.getSource().getServer().getLevel(Level.END);
        if (end == null) {
            throw END_NOT_LOADED.create();
        }
        return end;
    }

    private static ServerLevel dimension(final CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        return DimensionArgument.getDimension(context, DIMENSION);
    }

    private static BlockPos coordinates(final CommandContext<CommandSourceStack> context) {
        return new BlockPos(
                IntegerArgumentType.getInteger(context, "x"),
                0,
                IntegerArgumentType.getInteger(context, "z"));
    }

    private static List<String> presetIds() {
        return EndOceanPreset.PRESETS.stream().map(EndOceanPreset::id).toList();
    }

    private static String name(final ServerLevel level) {
        return level.dimension().identifier().toString();
    }

    private static int fail(final CommandSourceStack source, final String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }

    private static int status(
            final CommandContext<CommandSourceStack> context, final ServerLevel level) {
        final CommandSourceStack source = context.getSource();
        if (!EndOcean.generatesFromEndSettings(level.getChunkSource().getGenerator())) {
            return fail(
                    source,
                    "FloodedEnd: "
                            + name(level)
                            + " does not generate from the minecraft:end noise settings, so FloodedEnd leaves it alone.");
        }

        final EndOcean ocean = EndOcean.of(level);
        source.sendSuccess(
                () -> Component.literal("FloodedEnd: " + name(level) + ": " + ocean.describe()),
                false);
        return ocean.flooded()
                ? 1
                : fail(
                        source,
                        "FloodedEnd: "
                                + name(level)
                                + " is dry; the ocean world generation is not active.");
    }

    private static int listPresets(final CommandContext<CommandSourceStack> context) {
        final CommandSourceStack source = context.getSource();
        final ServerLevel end = source.getServer().getLevel(Level.END);
        for (EndOceanPreset preset : EndOceanPreset.PRESETS) {
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    "FloodedEnd preset "
                                            + preset.id()
                                            + ": End sea level "
                                            + preset.seaLevel()
                                            + " – "
                                            + preset.description()),
                    false);
        }

        final String state;
        if (!EndOceanPreset.installed(source.getServer())) {
            state = "not installed";
        } else if (EndOceanPreset.disabled(source.getServer())) {
            state = "installed but disabled";
        } else {
            state = "installed";
        }
        final String live = end == null ? "" : " (" + EndOcean.of(end).describe() + ")";
        source.sendSuccess(
                () ->
                        Component.literal(
                                "FloodedEnd: this world's preset data pack is "
                                        + state
                                        + live
                                        + ". Presets change world generation, so they apply to chunks generated after the next server start."),
                false);
        warnIfDisabled(source);
        return EndOceanPreset.PRESETS.size();
    }

    private static void warnIfDisabled(final CommandSourceStack source) {
        if (EndOceanPreset.installed(source.getServer())
                && EndOceanPreset.disabled(source.getServer())) {
            fail(
                    source,
                    "FloodedEnd: the preset data pack is disabled in this world and will not load. Run "
                            + "/datapack enable \""
                            + EndOceanPreset.PACK_ID
                            + "\", then restart the server.");
        }
    }

    private static int applyPreset(final CommandContext<CommandSourceStack> context) {
        final CommandSourceStack source = context.getSource();
        final String id = StringArgumentType.getString(context, "preset");
        final EndOceanPreset preset = EndOceanPreset.byId(id).orElse(null);
        if (preset == null) {
            return fail(
                    source,
                    "Unknown FloodedEnd preset '"
                            + id
                            + "'. Available: "
                            + String.join(", ", presetIds()));
        }

        try {
            preset.install(source.getServer());
        } catch (IOException error) {
            return fail(source, "Could not install the " + id + " preset: " + error.getMessage());
        }

        source.sendSuccess(
                () ->
                        Component.literal(
                                "FloodedEnd: installed the "
                                        + id
                                        + " preset (End sea level "
                                        + preset.seaLevel()
                                        + ") as "
                                        + EndOceanPreset.DIRECTORY
                                        + " in this world's data packs. Restart the server before generating "
                                        + "the chunks you want the new waterline in, then run /"
                                        + COMMAND_NAME
                                        + " status."),
                true);
        warnIfDisabled(source);
        return 1;
    }

    private static int clearPreset(final CommandContext<CommandSourceStack> context) {
        final CommandSourceStack source = context.getSource();
        try {
            if (!EndOceanPreset.remove(source.getServer())) {
                return fail(source, "No FloodedEnd preset is installed.");
            }
        } catch (IOException error) {
            return fail(source, "Could not clear the FloodedEnd preset: " + error.getMessage());
        }

        source.sendSuccess(
                () ->
                        Component.literal(
                                "FloodedEnd: cleared the preset data pack; this world generates the shipped End ocean again after the "
                                        + "next server start."),
                true);
        return 1;
    }

    private static int probe(
            final CommandContext<CommandSourceStack> context,
            final ServerLevel level,
            final BlockPos position) {
        final CommandSourceStack source = context.getSource();
        final int x = position.getX();
        final int z = position.getZ();
        if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
            return fail(source, "No " + name(level) + " chunk loaded at " + x + ", " + z + ".");
        }

        final EndOcean.Column column = EndOcean.probe(level, x, z);
        source.sendSuccess(
                () -> Component.literal("FloodedEnd: " + name(level) + " " + column.describe()),
                false);
        return column.isFlooded() ? 1 : 0;
    }
}
