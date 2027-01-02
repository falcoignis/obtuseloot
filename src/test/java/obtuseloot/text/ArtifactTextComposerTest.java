package obtuseloot.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArtifactTextComposerTest {
    @Test void everyTextGivesAnIndexIntoAList() {
        assertEquals(Integer.MIN_VALUE, "polygenelubricants".hashCode(), "A text whose hash has no positive counterpart");
        assertEquals(0, ArtifactTextComposer.positive("polygenelubricants"));
        for (String text : new String[]{"", "a", "a hound's memory", "zzzzzzzz"}) assertEquals(Math.abs(text.hashCode()), ArtifactTextComposer.positive(text));
    }
}
