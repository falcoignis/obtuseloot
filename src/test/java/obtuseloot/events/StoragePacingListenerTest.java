package obtuseloot.events;

import obtuseloot.artifacts.Artifact;
import obtuseloot.persistence.PlayerStateStore;
import obtuseloot.reputation.ArtifactReputation;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.world.WorldSaveEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** A world save waits for the store's writer, but not again and again; an arriving player's records are read ahead. */
class StoragePacingListenerTest {
    private static final Logger QUIET = Logger.getAnonymousLogger();
    static { QUIET.setUseParentHandlers(false); }

    private final List<Long> waits = new ArrayList<>();
    private final List<UUID> prefetched = new ArrayList<>();
    private boolean stored = true;
    private final PlayerStateStore store = new PlayerStateStore() {
        @Override public void saveArtifact(UUID playerId, Artifact artifact) { }
        @Override public Artifact loadArtifact(UUID playerId) { return null; }
        @Override public void saveReputation(UUID playerId, ArtifactReputation reputation) { }
        @Override public ArtifactReputation loadReputation(UUID playerId) { return null; }
        @Override public boolean awaitWrites(long millis) { waits.add(millis); return stored; }
        @Override public void prefetchPlayer(UUID playerId) { prefetched.add(playerId); }
    };
    private final AtomicLong clock = new AtomicLong();
    private final StoragePacingListener listener = new StoragePacingListener(store, QUIET, clock::get);

    @Test void everyWorldSaveGivesTheWriterASecondUnlessTheLastWaitWasInVain() {
        listener.onWorldSave(new WorldSaveEvent(null));
        listener.onWorldSave(new WorldSaveEvent(null));
        assertEquals(List.of(1_000L, 1_000L), waits, "a writer that keeps up is waited for at every world save, and that costs nothing");
        // The writer cannot store what it holds. One save covers several worlds; only the first of them waits.
        stored = false;
        listener.onWorldSave(new WorldSaveEvent(null));
        listener.onWorldSave(new WorldSaveEvent(null));
        listener.onWorldSave(new WorldSaveEvent(null));
        assertEquals(3, waits.size());
        clock.addAndGet(TimeUnit.SECONDS.toNanos(11));
        listener.onWorldSave(new WorldSaveEvent(null));
        assertEquals(4, waits.size(), "the next save, later, waits again");
        clock.addAndGet(TimeUnit.SECONDS.toNanos(11));
        stored = true;
        listener.onWorldSave(new WorldSaveEvent(null));
        listener.onWorldSave(new WorldSaveEvent(null));
        assertEquals(6, waits.size());
    }

    @Test void aPlayerWhoMayJoinIsReadAheadAndOneWhoMayNotIsNot() throws Exception {
        UUID allowed = new UUID(1, 1);
        UUID refused = new UUID(1, 2);
        listener.onPreLogin(login("allowed", allowed));
        var kicked = login("refused", refused);
        kicked.setLoginResult(AsyncPlayerPreLoginEvent.Result.KICK_BANNED);
        listener.onPreLogin(kicked);
        assertEquals(List.of(allowed), prefetched);
    }

    private static AsyncPlayerPreLoginEvent login(String name, UUID id) throws Exception {
        var profile = (com.destroystokyo.paper.profile.PlayerProfile) Proxy.newProxyInstance(
                StoragePacingListenerTest.class.getClassLoader(), new Class<?>[]{com.destroystokyo.paper.profile.PlayerProfile.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getId", "getUniqueId" -> id;
                    case "getName" -> name;
                    default -> null;
                });
        InetAddress address = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
        return new AsyncPlayerPreLoginEvent(name, address, address, id, false, profile);
    }
}
