package obtuseloot;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What onEnable and onDisable do cannot run without a server, so these read the source. */
class PluginLifecycleTest {
    /** They were read by /ol reload only, so a restart forgot every name an operator had added. */
    @Test
    void theNamePoolsAreLoadedAtStartBeforeAnythingUsesThem() throws Exception {
        String enable = between("public void onEnable()", "public ConfigReload.Result reloadRuntime()");
        int load = enable.indexOf("NamePoolManager.initialize(this)");
        assertTrue(load >= 0 && load < enable.indexOf("PersistenceBootstrap.initialize("), "load the pools before the engine starts");
    }

    /** A report written at start holds only zeros and replaces the numbers of the last session. */
    @Test
    void theTriggerReportIsWrittenAtShutdownOnly() throws Exception {
        assertTrue(between("public void onDisable()", "private void writeInitialReports()").contains("triggerSubscriptionReportPath()"));
        assertFalse(between("private void writeInitialReports()", "public static ObtuseLoot get()").contains("triggerSubscriptionReportPath()"));
        assertFalse(between("public void onEnable()", "public ConfigReload.Result reloadRuntime()").contains("triggerSubscriptionReportPath()"));
    }

    /** The storage writes what was handed over when it closes, so nothing that fails before it may keep it from closing. */
    @Test
    void everyStepOfAShutdownIsReachedWhateverFailsBeforeIt() throws Exception {
        String disable = between("public void onDisable()", "private void shutdownStep(");
        for (String step : new String[]{"engineScheduler::stopAll", "artifactManager::saveAll", "reputationManager::saveAll", "localEcosystem::save",
                "this::saveEvolutionState", "persistenceManager::close", "engine::shutdown"}) {
            assertTrue(disable.contains(", " + step + ");"), step + " must run as a shutdown step");
        }
    }

    /** With the letters of the server's own language a Turkish "DRIFT" becomes "drıft", which names nothing. */
    @Test
    void wordsAreLoweredTheSameOnEveryServer() throws Exception {
        try (var files = Files.walk(Path.of("src/main/java"))) {
            var wrong = new java.util.ArrayList<String>();
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList())
                if (Files.readString(file).matches("(?s).*to(Lower|Upper)Case\\(\\).*")) wrong.add(file.toString());
            assertTrue(wrong.isEmpty(), "Give Locale.ROOT in " + wrong);
        }
    }

    private static String between(String start, String end) throws Exception {
        String source = Files.readString(Path.of("src/main/java/obtuseloot/ObtuseLoot.java"));
        int from = source.indexOf(start), to = source.indexOf(end);
        assertTrue(from >= 0 && to > from, start + " .. " + end);
        return source.substring(from, to);
    }
}
