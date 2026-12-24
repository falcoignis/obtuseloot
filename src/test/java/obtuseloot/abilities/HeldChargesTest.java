package obtuseloot.abilities;

import obtuseloot.abilities.effects.SenseEffect;
import obtuseloot.abilities.sense.Charge;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.artifacts.Artifact;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HeldChargesTest {
    @Test void readingChargesCountsTheTimePassedAndWritesNothing() {
        var owner = UUID.randomUUID();
        var player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (self, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> owner;
                    case "getStatistic" -> 1000;
                    default -> throw new AssertionError(method.getName());
                });
        var registry = new AbilityRegistry().implementedOnly();
        var template = registry.templateById(SenseEffect.ID);
        var effect = registry.registrationById(SenseEffect.ID).liveEffect();
        var item = new Artifact(owner, "iron_sword");
        var held = definition(registry, template, "on_jump holds 2 by clock tell holder.do-push-up-2");
        assertEquals(held.name() + " 2/2", effect.heldCharges(held, item, player));
        var spent = new Charge(1, System.currentTimeMillis(), null);
        item.setAbilityCharge(held.id(), spent);
        assertEquals(held.name() + " 1/2", effect.heldCharges(held, item, player));
        var longAgo = new Charge(2, 1, null);
        item.setAbilityCharge(held.id(), longAgo);
        assertEquals(held.name() + " 2/2", effect.heldCharges(held, item, player));
        assertEquals(longAgo, item.abilityCharge(held.id()), "a placeholder changes nothing");
        assertNull(effect.heldCharges(definition(registry, template, "on_jump tell holder.do-push-up-2"), item, player));
    }

    private static AbilityDefinition definition(AbilityRegistry registry, AbilityTemplate template, String program) {
        var stored = new StoredAbilities("test", List.of(StoredAbilities.entry(template, Sense.parse(program))));
        return stored.ability(stored.entries().getFirst().id(), registry);
    }
}
