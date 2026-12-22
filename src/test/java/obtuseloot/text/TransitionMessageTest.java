package obtuseloot.text;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactSeedFactory;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.memory.ArtifactMemoryEvent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TransitionMessageTest {
    private final ArtifactTextResolver resolver = new ArtifactTextResolver();

    @Test
    void saysWhichItemChangedAndWhatItBecame() {
        Artifact boots = new Artifact(UUID.randomUUID(), EquipmentArchetype.DIAMOND_BOOTS);
        assertEquals("§6Your boots converged: §fReaper Vow\n§7§oStory.", TransitionMessage.of("§6", boots, "converged", "reaper-vow", "Story."));
        assertEquals("§dYour boots awakened: §fExecutioner's Oath\n§7§oStory.",
                TransitionMessage.of("§d", boots, "awakened", "Executioner's Oath", "Story."));
    }

    /** Seen in rendered samples: "It leans toward volatile, slowly and without apology. Strain leaves" and "Impact is how it insists on". */
    @Test
    void messagesAreAlwaysWholeSentences() {
        List<ArtifactTextChannel> chat = List.of(ArtifactTextChannel.DRIFT, ArtifactTextChannel.AWAKENING, ArtifactTextChannel.CONVERGENCE);
        for (EquipmentArchetype archetype : EquipmentArchetype.values()) {
            for (long seed = 1; seed <= 6; seed++) {
                Artifact item = new Artifact(new UUID(1, seed), archetype);
                new ArtifactSeedFactory().applySeedProfile(item, seed * 7919 + archetype.ordinal());
                item.setAwakeningPath("Stormblade");
                if (seed % 2 == 0) item.setConvergencePath("sky-bastion");
                item.setInstabilityState("surge", System.currentTimeMillis() + 60_000L);
                item.getMemory().record(ArtifactMemoryEvent.FIRST_KILL);
                for (ArtifactTextChannel channel : chat) {
                    String text = resolver.compose(item, channel, "volatile");
                    assertTrue(text.matches("[A-Z][^.]+\\.( [A-Z][^.]+\\.)?"), channel + ": " + text);
                    assertFalse(text.matches(".*\\b(with|second|in|toward|as|of)\\.?$|.*A second settles.*"), channel + ": " + text);
                }
            }
        }
    }

    /** A sentence was also broken when a repeated word was removed from it: "A second settles in without asking leave." */
    @Test
    void aRepeatedWordIsNotCutOutOfASentence() {
        var identity = resolver.identityFor(new Artifact(UUID.randomUUID(), EquipmentArchetype.DIAMOND_SWORD));
        String motif = identity.motifs().getFirst();
        String text = "Its name returns with a " + motif + ". A second " + motif + " settles in.";
        assertEquals(text, new ArtifactTextToneValidator().validate(ArtifactTextChannel.AWAKENING, identity, text, 14));
        assertEquals("Its name returns with a " + motif + ".", new ArtifactTextToneValidator().validate(ArtifactTextChannel.AWAKENING, identity, text, 8));
        assertEquals("One two three four.", new ArtifactTextToneValidator().validate(ArtifactTextChannel.DRIFT, identity, "One two three four.", 2),
                "half a sentence says nothing");
    }
}
