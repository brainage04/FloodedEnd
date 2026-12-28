package io.github.brainage04.floodedend;

import java.net.Proxy;
import java.util.Optional;
import net.minecraft.SystemReport;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WorldStem;
import net.minecraft.server.level.progress.LoggingLevelLoadListener;
import net.minecraft.server.notifications.NotificationManager;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.debugchart.LocalSampleLogger;
import net.minecraft.util.debugchart.SampleLogger;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * A server for one restart phase that keeps the selected world's registries and enables structure
 * generation. The GameTest server's own options disable structures and use its own all-pack
 * registries for every {@code ServerLevel}, so the restart test cannot use it to prove city and
 * ship generation.
 */
final class RestartFixtureServer extends MinecraftServer {
    private final WorldStem stem;
    private final LocalSampleLogger sampleLogger = new LocalSampleLogger(4);

    RestartFixtureServer(
            final MinecraftServer host,
            final LevelStorageSource.LevelStorageAccess access,
            final PackRepository packs,
            final WorldStem stem) {
        super(
                Thread.currentThread(),
                access,
                packs,
                stem,
                Optional.empty(),
                Proxy.NO_PROXY,
                DataFixers.getDataFixer(),
                host.services(),
                LoggingLevelLoadListener.forDedicatedServer(),
                false,
                new NotificationManager());
        this.stem = stem;
        this.setPlayerList(host.getPlayerList());
    }

    void closeStem() {
        this.stem.close();
    }

    @Override
    protected boolean initServer() {
        return false;
    }

    @Override
    protected SampleLogger getTickTimeLogger() {
        return this.sampleLogger;
    }

    @Override
    public boolean isTickTimeLoggingEnabled() {
        return false;
    }

    @Override
    public SystemReport fillServerSystemReport(final SystemReport report) {
        return report;
    }

    @Override
    public LevelBasedPermissionSet operatorUserPermissions() {
        return LevelBasedPermissionSet.OWNER;
    }

    @Override
    public PermissionSet getFunctionCompilationPermissions() {
        return LevelBasedPermissionSet.OWNER;
    }

    @Override
    public boolean shouldRconBroadcast() {
        return false;
    }

    @Override
    public boolean isDedicatedServer() {
        return true;
    }

    @Override
    public int getRateLimitPacketsPerSecond() {
        return 0;
    }

    @Override
    public int getCommandSpamThresholdSeconds() {
        return 0;
    }

    @Override
    public int getChatSpamThresholdSeconds() {
        return 0;
    }

    @Override
    public boolean useNativeTransport() {
        return false;
    }

    @Override
    public boolean isPublished() {
        return false;
    }

    @Override
    public boolean shouldInformAdmins() {
        return false;
    }

    @Override
    public boolean isSingleplayerOwner(final NameAndId nameAndId) {
        return false;
    }

    @Override
    public int getMaxPlayers() {
        return 1;
    }
}
