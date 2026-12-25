package obtuseloot.integrations;

import net.luckperms.api.context.ContextConsumer;
import net.luckperms.api.context.ContextManager;
import obtuseloot.artifacts.Artifact;
import obtuseloot.equipment.EquipmentViews;
import obtuseloot.equipment.EquippedArtifact;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class LuckPermsContextsTest {
    private final UUID id = UUID.randomUUID();
    private final List<Object> calls = new ArrayList<>();

    @Test void contextsFollowWhatIsWornAndAChangeIsSignalledOnce() {
        var views = new EquipmentViews();
        var player = proxy(Player.class, (name, args) -> { assertEquals("getUniqueId", name); return id; });
        var manager = proxy(ContextManager.class, (name, args) -> { calls.add(name); return null; });
        var stop = LuckPermsContexts.register(manager, views, uuid -> player);
        var calculator = new LuckPermsContexts(views);
        assertEquals(contexts("false", "false", "false"), calculate(calculator, player));

        var item = new Artifact(id, "iron_sword");
        worn(views, item);
        worn(views, item);
        assertEquals(contexts("true", "false", "false"), calculate(calculator, player));
        item.setAwakeningPath("some path");
        worn(views, item);
        assertEquals(contexts("true", "true", "false"), calculate(calculator, player));
        item.setConvergencePath("some recipe");
        worn(views, item);
        assertEquals(contexts("true", "true", "true"), calculate(calculator, player));
        views.remove(id);
        views.remove(id);
        assertEquals(contexts("false", "false", "false"), calculate(calculator, player));
        assertEquals(List.of("registerCalculator", "signalContextUpdate", "signalContextUpdate", "signalContextUpdate",
                "signalContextUpdate"), calls);

        calls.clear();
        stop.run();
        worn(views, item);
        assertEquals(List.of("unregisterCalculator"), calls);
    }

    private void worn(EquipmentViews views, Artifact item) {
        views.publish(id, Map.of(EquipmentSlot.HAND, new EquippedArtifact(EquipmentSlot.HAND, item)), Map.of(), Set.of());
    }
    private static Map<String, String> contexts(String equipped, String awakened, String converged) {
        return Map.of("obtuseloot:equipped", equipped, "obtuseloot:awakened", awakened, "obtuseloot:converged", converged);
    }
    private static Map<String, String> calculate(LuckPermsContexts calculator, Player player) {
        var found = new HashMap<String, String>();
        calculator.calculate(player, proxy(ContextConsumer.class, (name, args) -> { found.put((String) args[0], (String) args[1]); return null; }));
        return found;
    }
    private interface Answer { Object to(String name, Object[] args); }
    private static <T> T proxy(Class<T> type, Answer answer) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (self, method, args) -> answer.to(method.getName(), args)));
    }
}
