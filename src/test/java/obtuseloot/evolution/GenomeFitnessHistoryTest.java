package obtuseloot.evolution;

import obtuseloot.abilities.*;
import obtuseloot.abilities.genome.GenomeRevision;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GenomeFitnessHistoryTest {
    private static UtilityOutcomeRecord outcome(long revision) {
        return new UtilityOutcomeRecord("a", AbilityMechanic.PULSE, AbilityTrigger.ON_WORLD_SCAN, AbilityExecutionStatus.SUCCESS,
                AbilityOutcomeType.INFORMATION, true, false, 0.8D, 2.8D, "ambient", revision, "seen-" + revision, null, new GenomeRevision(5, revision));
    }

    @Test void anItemUsedForLongKeepsItsNewestRevisionsAndNoEndlessRecord() {
        var history = new GenomeFitnessHistory();
        for (long revision = 0; revision < 500; revision++) history.record(outcome(revision));
        assertEquals(GenomeFitnessHistory.KEPT, history.revisions().size());
        assertFalse(history.signals(new GenomeRevision(5, 499)).isEmpty(), "The current one is what selection reads");
        assertTrue(history.signals(new GenomeRevision(5, 0)).isEmpty());
        var saved = new YamlConfiguration();
        history.writeTo(saved, "fitness");
        assertEquals(history.revisions(), GenomeFitnessHistory.readFrom(saved, "fitness").revisions());
    }

    /** Records from before there was an end to them are read, and are short from then on. */
    @Test void aLongRecordIsReadAndShortened() {
        var saved = new YamlConfiguration();
        saved.set("fitness.revision-count", 40);
        for (int i = 0; i < 40; i++) {
            var one = new GenomeFitnessHistory();
            one.record(outcome(i));
            var part = new YamlConfiguration();
            one.writeTo(part, "fitness");
            for (String key : part.getConfigurationSection("fitness.revisions.0").getKeys(true)) {
                Object value = part.get("fitness.revisions.0." + key);
                if (!(value instanceof org.bukkit.configuration.ConfigurationSection)) saved.set("fitness.revisions." + i + "." + key, value);
            }
        }
        var read = GenomeFitnessHistory.readFrom(saved, "fitness");
        assertEquals(GenomeFitnessHistory.KEPT, read.revisions().size());
        assertFalse(read.signals(new GenomeRevision(5, 39)).isEmpty());
    }
}
