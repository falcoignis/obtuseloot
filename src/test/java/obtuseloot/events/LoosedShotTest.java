package obtuseloot.events;

import org.bukkit.entity.Arrow;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

/** Seen on a server: when a bow's event is raised the shot is not in the world yet, and nothing done to it then took. */
class LoosedShotTest {
    private static Arrow arrow(boolean[] there) {
        return (Arrow) Proxy.newProxyInstance(Arrow.class.getClassLoader(), new Class<?>[] {Arrow.class},
                (proxy, method, args) -> method.getName().equals("isValid") ? (Object) there[0] : null);
    }

    @Test void aShotBeingLoosedIsAnsweredOnceItFlies() {
        boolean[] there = {false};
        var later = new ArrayList<Runnable>();
        var answered = new ArrayList<String>();
        ReactionAbilityListener.onceThere(arrow(there), later::add, () -> answered.add("loosed"));
        assertTrue(answered.isEmpty(), "not while it is not in the world");
        assertEquals(1, later.size(), "but at the start of the next tick");
        there[0] = true;
        later.forEach(Runnable::run);
        assertEquals(java.util.List.of("loosed"), answered);
    }

    @Test void aShotThatFliesAlreadyIsAnsweredAtOnce() {
        var later = new ArrayList<Runnable>();
        var answered = new ArrayList<String>();
        ReactionAbilityListener.onceThere(arrow(new boolean[] {true}), later::add, () -> answered.add("loosed"));
        assertEquals(java.util.List.of("loosed"), answered);
        assertTrue(later.isEmpty());
    }
}
