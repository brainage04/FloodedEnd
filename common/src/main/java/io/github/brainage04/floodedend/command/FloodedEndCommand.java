package io.github.brainage04.floodedend.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.floodedend.EndOcean;
import io.github.brainage04.floodedend.EndOceanPreset;
import io.github.brainage04.floodedend.FloodedEnd;
import java.io.IOException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.jetbrains.annotations.Nullable;

public final class FloodedEndCommand {
    public static final String COMMAND_NAME = "floodedend";
    private static final String DIMENSION = "dimension";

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
                                                        (context, builder) -> {
                                                            presetIds().forEach(builder::suggest);
                                                            return builder.buildFuture();
                                                        })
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

    private static @Nullable ServerLevel end(final CommandContext<CommandSourceStack> context) {
        return context.getSource().getServer().getLevel(Level.END);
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

    private static int fail(final CommandSourceStack source, final String message) {
        source.sendFailure(chat(ChatFormatting.RED, Component.literal(message)));
        return 0;
    }

    private static void inform(final CommandSourceStack source, final Component message) {
        source.sendSuccess(() -> chat(ChatFormatting.WHITE, message), false);
    }

    private static void succeed(final CommandSourceStack source, final String message) {
        source.sendSuccess(() -> chat(ChatFormatting.GREEN, Component.literal(message)), true);
    }

    private static Component chat(final ChatFormatting colour, final Component message) {
        return Component.empty()
                .append(
                        Component.literal("[" + FloodedEnd.MOD_NAME + "] ")
                                .withStyle(ChatFormatting.GRAY))
                .append(message.copy().withStyle(colour));
    }

    private static int status(
            final CommandContext<CommandSourceStack> context, @Nullable final ServerLevel level) {
        final CommandSourceStack source = context.getSource();
        if (level == null) {
            return fail(source, "The End is not loaded.");
        }
        return reportOcean(source, level.getChunkSource().getGenerator());
    }

    public static int reportOcean(final CommandSourceStack source, final ChunkGenerator generator) {
        if (!EndOcean.generatesFromEndSettings(generator)) {
            return fail(source, "That dimension is not generated as an End, so it has no End sea.");
        }

        final EndOcean ocean = EndOcean.of(generator);
        if (!ocean.flooded()) {
            return fail(source, "The End is dry: its ocean is not active.");
        }
        inform(source, ocean.describe());
        return 1;
    }

    private static int listPresets(final CommandContext<CommandSourceStack> context) {
        final CommandSourceStack source = context.getSource();
        final ServerLevel end = end(context);
        final MutableComponent answer =
                Component.empty()
                        .append(Component.literal("Presets:").withStyle(ChatFormatting.GRAY));
        for (EndOceanPreset preset : EndOceanPreset.PRESETS) {
            answer.append(Component.literal("\n- ").withStyle(ChatFormatting.GRAY))
                    .append(
                            preset.displayName()
                                    + " (sea level "
                                    + preset.seaLevel()
                                    + "): "
                                    + preset.description()
                                    + " ")
                    .append(applyLink(preset));
        }

        final String state;
        if (!EndOceanPreset.installed(source.getServer())) {
            state = "not installed";
        } else if (EndOceanPreset.disabled(source.getServer())) {
            state = "installed but turned off";
        } else {
            state = "installed";
        }
        answer.append("\n").append(EndOcean.row("Preset", Component.literal(state)));
        if (end != null) {
            answer.append("\n").append(EndOcean.of(end).describe());
        }
        answer.append("\nPresets apply to chunks generated after the next server start.");
        inform(source, answer);
        warnIfDisabled(source);
        return EndOceanPreset.PRESETS.size();
    }

    /** Puts the command in the chat box, since it writes into the world. */
    private static Component applyLink(final EndOceanPreset preset) {
        final String command = "/" + COMMAND_NAME + " preset apply " + preset.id();
        return Component.literal("[Apply]")
                .withStyle(
                        style ->
                                style.withColor(ChatFormatting.AQUA)
                                        .withClickEvent(new ClickEvent.SuggestCommand(command))
                                        .withHoverEvent(
                                                new HoverEvent.ShowText(
                                                        Component.literal(command))));
    }

    /** A failure, which also reaches a player who has turned command feedback off. */
    private static void warnIfDisabled(final CommandSourceStack source) {
        if (EndOceanPreset.installed(source.getServer())
                && EndOceanPreset.disabled(source.getServer())) {
            source.sendFailure(
                    Component.literal(
                            "The preset is disabled in this world and will not load. Run "
                                    + "/datapack enable \""
                                    + EndOceanPreset.PACK_ID
                                    + "\", then restart the server."));
        }
    }

    private static int applyPreset(final CommandContext<CommandSourceStack> context) {
        final CommandSourceStack source = context.getSource();
        final String id = StringArgumentType.getString(context, "preset");
        final EndOceanPreset preset = EndOceanPreset.byId(id).orElse(null);
        if (preset == null) {
            return fail(
                    source,
                    "Unknown preset '" + id + "'. Available: " + String.join(", ", presetIds()));
        }

        try {
            preset.install(source.getServer());
        } catch (IOException error) {
            return fail(
                    source,
                    "Could not install the "
                            + preset.displayName()
                            + " preset: "
                            + error.getMessage());
        }

        succeed(
                source,
                "Installed the "
                        + preset.displayName()
                        + " preset (sea level "
                        + preset.seaLevel()
                        + "). It applies to End chunks generated after the next server start.");
        warnIfDisabled(source);
        return 1;
    }

    private static int clearPreset(final CommandContext<CommandSourceStack> context) {
        final CommandSourceStack source = context.getSource();
        try {
            if (!EndOceanPreset.remove(source.getServer())) {
                return fail(source, "No preset is installed.");
            }
        } catch (IOException error) {
            return fail(source, "Could not clear the preset: " + error.getMessage());
        }

        succeed(
                source,
                "Cleared the preset. End chunks generated after the next server start get sea level "
                        + EndOceanPreset.MOORED.seaLevel()
                        + " again.");
        return 1;
    }

    private static int probe(
            final CommandContext<CommandSourceStack> context,
            @Nullable final ServerLevel level,
            final BlockPos position) {
        final CommandSourceStack source = context.getSource();
        if (level == null) {
            return fail(source, "The End is not loaded.");
        }
        final int x = position.getX();
        final int z = position.getZ();
        if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
            return fail(source, "The chunk at " + x + ", " + z + " is not loaded.");
        }

        final EndOcean.Column column = EndOcean.probe(level, x, z);
        inform(source, column.describe());
        return column.isFlooded() ? 1 : 0;
    }
}
