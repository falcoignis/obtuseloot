package obtuseloot.analytics;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TraitInteractionReportTest {
    @TempDir
    Path folder;

    /** With nobody online there are no traits, and the image used to fail on the first cell of an empty list. */
    @Test
    void anEmptyServerStillGetsAHeatmapAndAReport() throws Exception {
        var matrix = new TraitInteractionAnalyzer().analyze(List.of(), List.of());
        var files = new InteractionHeatmapExporter().export(matrix, folder.resolve("heatmap.png"), folder.resolve("matrix.csv"));
        assertNotNull(ImageIO.read(files.heatmapPath().toFile()));
        assertEquals("trait\n", Files.readString(files.matrixCsvPath()));

        new TraitInteractionReportWriter().write(folder.resolve("report.md"), matrix);
        assertTrue(Files.readString(folder.resolve("report.md")).contains("**Sample size:** 0"));
    }

    @Test
    void aTraitIsNotPairedWithItself() {
        var matrix = new TraitCorrelationMatrix();
        matrix.incrementPairs(List.of("resonance", "volatility", "kineticBias"));
        matrix.incrementPairs(List.of("resonance", "volatility"));
        matrix.incrementPairs(List.of("resonance"));

        assertEquals(List.of(Map.entry("resonance × volatility", 2)), matrix.topPairs(1));
        assertEquals(3, matrix.topPairs(10).size());
        assertEquals(3, matrix.leastFrequentPairs(10).size());
        assertEquals(3, matrix.get("resonance", "resonance"), "the heatmap keeps its diagonal");
    }
}
