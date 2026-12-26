package obtuseloot.protection;

import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Another plugin's record of which blocks a player placed, which a question about building must not change.
 *
 * <p>AuraSkills marks the block of every placement event, taken back or not, and gives no experience for breaking a
 * marked block: seen on a server on 2026-12-26, a question about a log left it marked. Its published API can tell
 * whether a block is marked and cannot take a mark off, so the mark is taken off through the plugin's own region
 * manager, found by reflection. A version that names things otherwise is named once in the log; with it the mark stays.
 */
public interface PlacedMarks {
    boolean marked(Block block);
    /** Takes off a mark that a question put there. */
    void unmark(Block block);

    PlacedMarks NONE = new PlacedMarks() {
        @Override public boolean marked(Block block) { return false; }
        @Override public void unmark(Block block) { }
    };

    /** {@code plugin} is AuraSkills' plugin instance, or null when it is not installed. */
    static PlacedMarks auraSkills(Plugin plugin, Logger logger) {
        if (plugin == null || !plugin.isEnabled()) return NONE;
        try {
            return auraSkills((Object) plugin, logger);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            logger.warning("AuraSkills is installed but its record of placed blocks could not be reached (" + failure
                    + "). A question about building may leave a block marked as placed by a player; leave build out of protection.ask-by-events to avoid that.");
            return NONE;
        }
    }
    static PlacedMarks auraSkills(Object plugin, Logger logger) throws ReflectiveOperationException {
        Method regions = plugin.getClass().getMethod("getRegionManager");
        Class<?> manager = regions.getReturnType();
        Method marked = manager.getMethod("isPlacedBlock", Block.class), remove = manager.getMethod("removePlacedBlock", Block.class);
        return new PlacedMarks() {
            private boolean failed;
            @Override public boolean marked(Block block) {
                if (failed) return false;
                try { return (boolean) marked.invoke(regions.invoke(plugin), block); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError failure) { fail(failure); return false; }
            }
            @Override public void unmark(Block block) {
                if (failed) return;
                try { remove.invoke(regions.invoke(plugin), block); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError failure) { fail(failure); }
            }
            private void fail(Throwable failure) {
                failed = true;
                logger.log(Level.WARNING, "AuraSkills' record of placed blocks could not be read; marks that questions leave are not taken off until the next start", failure);
            }
        };
    }
}
