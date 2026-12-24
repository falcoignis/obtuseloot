package obtuseloot.integrations;

import dev.aurelium.auraskills.api.user.SkillsUser;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class StateLineTest {
    private final UUID id = UUID.randomUUID();
    private final List<String> plain = new ArrayList<>(), aura = new ArrayList<>();
    private boolean loaded = true;
    private final Player player = proxy(Player.class, (name, args) -> switch (name) {
        case "getUniqueId" -> id;
        case "sendActionBar" -> { plain.add((String) args[0]); yield null; }
        default -> throw new AssertionError(name);
    });
    private final SkillsUser user = proxy(SkillsUser.class, (name, args) -> switch (name) {
        case "isLoaded" -> loaded;
        case "sendActionBar" -> { aura.add(args[0] + " " + args[1] + " " + args[2]); yield null; }
        default -> throw new AssertionError(name);
    });

    @AfterEach void reset() { StateLine.owner(null); }

    @Test void withoutAnOwnerItIsThePlainLine() {
        StateLine.send(player, "one");
        assertEquals(List.of("one"), plain);
    }
    @Test void aLoadedAuraSkillsUserIsShownTheLineForAWhile() {
        StateLine.owner(new AuraSkillsStateLine(uuid -> user));
        StateLine.send(player, "\u00a7bone");
        assertEquals(List.of("\u00a7bone 3 SECONDS"), aura);
        assertTrue(plain.isEmpty());
    }
    @Test void anUnloadedOrMissingUserOrAFailureFallsBackToThePlainLine() {
        StateLine.owner(new AuraSkillsStateLine(uuid -> user));
        loaded = false;
        StateLine.send(player, "unloaded");
        StateLine.owner(new AuraSkillsStateLine(uuid -> null));
        StateLine.send(player, "missing");
        StateLine.owner(new AuraSkillsStateLine(uuid -> { throw new IllegalStateException(); }));
        StateLine.send(player, "failed");
        StateLine.owner((who, text) -> { throw new NoClassDefFoundError(); });
        StateLine.send(player, "absent");
        assertEquals(List.of("unloaded", "missing", "failed", "absent"), plain);
        assertTrue(aura.isEmpty());
    }

    private interface Answer { Object to(String name, Object[] args); }
    private static <T> T proxy(Class<T> type, Answer answer) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (self, method, args) -> answer.to(method.getName(), args)));
    }
}
