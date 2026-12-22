package obtuseloot.memory;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArtifactMemoryTest {
    /**
     * Awakening and convergence build an item's next seed from this. The expected value is written out because a hash
     * that changes with each JVM, as enum keys give, would still agree with itself inside one test run.
     */
    @Test
    void hashIsTheSameInEveryJvm() {
        ArtifactMemory memory = new ArtifactMemory();
        memory.record(ArtifactMemoryEvent.FIRST_KILL);
        memory.record(ArtifactMemoryEvent.LONG_BATTLE);
        memory.record(ArtifactMemoryEvent.LONG_BATTLE);

        assertEquals(("FIRST_KILL".hashCode() ^ 1) + ("LONG_BATTLE".hashCode() ^ 2), memory.stableHash());
        assertEquals(Map.of(ArtifactMemoryEvent.FIRST_KILL, 1, ArtifactMemoryEvent.LONG_BATTLE, 2), memory.snapshot());
        assertEquals(List.of(ArtifactMemoryEvent.FIRST_KILL, ArtifactMemoryEvent.LONG_BATTLE), List.copyOf(memory.snapshot().keySet()));
    }
}
