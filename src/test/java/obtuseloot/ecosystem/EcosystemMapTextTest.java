package obtuseloot.ecosystem;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The first native run showed operators "Hotspot: ecosystem:lineage-" and a UUID in the action bar. */
class EcosystemMapTextTest {
    @Test
    void theActionBarSaysWhereToLook() {
        World here = world(), elsewhere = world();
        Location viewer = new Location(here, 0, 64, 0);
        assertEquals("right here", EcosystemMapRenderer.whereIs(viewer, new Location(here, 1, 64, 1)));
        assertEquals("25 blocks away", EcosystemMapRenderer.whereIs(viewer, new Location(here, 0, 79, 20)));
        assertEquals("in another world", EcosystemMapRenderer.whereIs(viewer, new Location(elsewhere, 0, 64, 0)));
    }

    private static World world() {
        return (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[]{World.class}, (proxy, method, args) -> switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "world";
            default -> throw new AssertionError("Unexpected API call " + method.getName());
        });
    }
}
