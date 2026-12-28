package obtuseloot.events;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import static org.junit.jupiter.api.Assertions.*;

/** A click on a creature that the game used for a trade or a mount asks nothing of the item in hand. */
class TakenClickTest {
    private static <T> T fake(Class<T> type, java.util.Map<String, Object> answers) {
        Object[] self = new Object[1];
        self[0] = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> answers.get(method.getName());
        });
        return type.cast(self[0]);
    }
    /** {@code holder}: whose things the open window shows; null for the player's own pockets. */
    private static Player player(Object holder, Entity vehicle) {
        var answers = new java.util.HashMap<String, Object>();
        Player[] self = new Player[1];
        var top = new java.util.HashMap<String, Object>();
        answers.put("getVehicle", vehicle);
        self[0] = fake(Player.class, answers);
        top.put("getHolder", holder == null ? self[0] : holder);
        answers.put("getOpenInventory", fake(InventoryView.class, java.util.Map.of("getTopInventory", fake(Inventory.class, top))));
        return self[0];
    }

    @Test void aClickThatDidNothingInTheGameIsTheItems() {
        var cow = fake(Entity.class, java.util.Map.of());
        assertFalse(NonCombatAbilityListener.taken(player(null, null), cow), "only the player's own pockets are open");
        assertFalse(NonCombatAbilityListener.taken(player(null, fake(Entity.class, java.util.Map.of())), cow), "riding something else");
    }

    @Test void aClickThatOpenedATradeOrMountedTheCreatureIsNot() {
        var villager = fake(org.bukkit.entity.Villager.class, java.util.Map.of());
        assertTrue(NonCombatAbilityListener.taken(player(villager, null), villager), "a trade, or a mount's packs");
        assertTrue(NonCombatAbilityListener.taken(player(null, villager), villager), "on its back");
    }

    /**
     * What a click on a block asked for (a second review of round 17). A block of a kind that answers clicks took it,
     * unless the player crouched with something in hand: then the game itself lets no block answer, and the click is
     * for what they hold. A block that changed, or a hand that used what it held, took it whatever the block is.
     */
    @Test void aClickOnABlockIsTheGamesWhenTheBlockAnsweredOrChangedOrAHandWasUsed() {
        assertFalse(NonCombatAbilityListener.taken(false, false, true, false, false), "stone, and nothing happened");
        assertTrue(NonCombatAbilityListener.taken(true, false, true, false, false), "a chest, a lever, a fence");
        assertFalse(NonCombatAbilityListener.taken(true, true, true, false, false), "crouching with the item in hand: the chest does not open, so the click is the item's");
        assertTrue(NonCombatAbilityListener.taken(true, true, false, false, false), "crouching with empty hands the block answers as always");
        assertTrue(NonCombatAbilityListener.taken(false, false, true, true, false), "tilled, stripped, something placed");
        assertTrue(NonCombatAbilityListener.taken(true, true, true, true, false), "crouching and placing against a chest");
        assertTrue(NonCombatAbilityListener.taken(false, true, true, false, true), "a hand used what it held");
    }

    @Test void aHandWasUsedWhenWhatItHoldsIsLessOrMoreWornOrSomethingElseOrHeldUpOrARodWasCast() {
        var pick = new NonCombatAbilityListener.Hands.Held(org.bukkit.Material.IRON_PICKAXE, 1, 3);
        var torches = new NonCombatAbilityListener.Hands.Held(org.bukkit.Material.TORCH, 4, 0);
        var none = new NonCombatAbilityListener.Hands.Held(org.bukkit.Material.AIR, 0, 0);
        var before = new NonCombatAbilityListener.Hands(pick, torches, false);
        assertFalse(before.used(new NonCombatAbilityListener.Hands(pick, torches, false), false), "the same a tick later");
        assertTrue(before.used(new NonCombatAbilityListener.Hands(pick, new NonCombatAbilityListener.Hands.Held(org.bukkit.Material.TORCH, 3, 0), false), false), "one torch placed");
        assertTrue(before.used(new NonCombatAbilityListener.Hands(new NonCombatAbilityListener.Hands.Held(org.bukkit.Material.IRON_PICKAXE, 1, 4), torches, false), false), "more worn");
        assertTrue(before.used(new NonCombatAbilityListener.Hands(pick, none, false), false), "the last one gone");
        assertTrue(before.used(new NonCombatAbilityListener.Hands(pick, torches, false), true), "something held up: a shield, food, a bow");
        assertTrue(before.used(new NonCombatAbilityListener.Hands(pick, torches, true), false), "a rod cast");
        assertTrue(new NonCombatAbilityListener.Hands(pick, torches, true).used(before, false), "or pulled in");
        assertTrue(before.holds());
        assertFalse(new NonCombatAbilityListener.Hands(none, none, false).holds());
        assertTrue(new NonCombatAbilityListener.Hands(none, torches, false).holds(), "either hand");
    }

    /**
     * A third review found that the pose of a pet told to sit is not there a tick later (the pet takes it up when it
     * next thinks), so comparing the pose saw nothing. A click on one's own wolf, cat or parrot is the game's
     * whatever it shows: there is nothing else such a click does.
     */
    @Test void aClickOnOnesOwnPetOnALeadOrOnAFrameIsTheGames() {
        var me = java.util.UUID.randomUUID();
        var player = fake(Player.class, java.util.Map.of("getUniqueId", me));
        var state = new java.util.HashMap<String, Object>(java.util.Map.of("isTamed", true, "getOwnerUniqueId", me, "isLeashed", false, "isSitting", false));
        var wolf = fake(org.bukkit.entity.Wolf.class, state);
        var mine = NonCombatAbilityListener.Met.of(wolf, player);
        assertTrue(mine.own() && mine.taken(NonCombatAbilityListener.Met.of(wolf, player), true), "one's own wolf, which shows nothing of it a tick later");
        state.put("getOwnerUniqueId", java.util.UUID.randomUUID());
        var theirs = NonCombatAbilityListener.Met.of(wolf, player);
        assertFalse(theirs.own() || theirs.taken(NonCombatAbilityListener.Met.of(wolf, player), true), "somebody else's wolf does nothing for the click");
        state.put("isTamed", false); state.put("getOwnerUniqueId", me);
        assertFalse(NonCombatAbilityListener.Met.of(wolf, player).own(), "nor does a wild one");

        var cow = new java.util.HashMap<String, Object>(java.util.Map.of("isLeashed", false));
        var before = NonCombatAbilityListener.Met.of(fake(org.bukkit.entity.Cow.class, cow), player);
        assertFalse(before.taken(NonCombatAbilityListener.Met.of(fake(org.bukkit.entity.Cow.class, cow), player), true), "a cow as it was");
        assertTrue(before.taken(before, false), "what is no longer there a tick later was taken down by the click, as a knot on a fence is");
        cow.put("isLeashed", true);
        assertTrue(before.taken(NonCombatAbilityListener.Met.of(fake(org.bukkit.entity.Cow.class, cow), player), true), "it was put on a lead");
        // A boat can be on a lead too, and is no creature.
        var boat = new java.util.HashMap<String, Object>(java.util.Map.of("isLeashed", true));
        var tied = NonCombatAbilityListener.Met.of(fake(org.bukkit.entity.Boat.class, boat), player);
        boat.put("isLeashed", false);
        assertTrue(tied.leashed() && tied.taken(NonCombatAbilityListener.Met.of(fake(org.bukkit.entity.Boat.class, boat), player), true), "a boat came off its lead");
        assertTrue(NonCombatAbilityListener.Met.of(fake(org.bukkit.entity.ItemFrame.class, java.util.Map.of()), player).taken(null, true), "a frame turns what hangs in it at every click");
    }

    /**
     * A led animal tied to a fence post, or to another creature, leaves the lead in no hand and the clicked thing as
     * it was. The game says so itself when a lead is tied or untied, and the plugin keeps who and in which tick.
     */
    @Test void whoeverTiedOrUntiedALeadSinceTheClickUsedTheClickForThat() {
        int[] tick = {100};
        var leads = new NonCombatAbilityListener.Leads(() -> tick[0]);
        var me = java.util.UUID.randomUUID(); var other = java.util.UUID.randomUUID();
        int at = leads.now();
        assertFalse(leads.since(me, at), "nothing was tied");
        leads.tied(other);
        assertFalse(leads.since(me, at), "somebody else tied theirs");
        leads.tied(me);
        assertTrue(leads.since(me, at), "tied in the tick of the click");
        tick[0] = 101;
        assertTrue(leads.since(me, at), "and still known a tick later, when it is asked");
        assertFalse(leads.since(me, leads.now()), "a click in a later tick is another click");
        leads.forget(me);
        assertFalse(leads.since(me, at));
    }
}
