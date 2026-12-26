package obtuseloot.persistence;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Applies to every test (see META-INF/services). A store writes on a thread of its own; one that a test left open
 * could still be writing while the test's temporary folder is deleted, and the deletion would fail now and then.
 * Closing stores what they hold, which is what a server does when it stops.
 */
public final class CloseOpenStores implements AfterEachCallback {
    @Override
    public void afterEach(ExtensionContext context) {
        StorageThreads.closeOpen();
    }
}
