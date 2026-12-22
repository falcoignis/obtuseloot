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

    private static String between(String start, String end) throws Exception {
        String source = Files.readString(Path.of("src/main/java/obtuseloot/ObtuseLoot.java"));
        int from = source.indexOf(start), to = source.indexOf(end);
        assertTrue(from >= 0 && to > from, start + " .. " + end);
        return source.substring(from, to);
    }
}
