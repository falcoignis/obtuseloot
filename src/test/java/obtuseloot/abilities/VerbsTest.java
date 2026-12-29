package obtuseloot.abilities;

import obtuseloot.abilities.sense.Charge;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.verbs.Motion;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.artifacts.EquipmentArchetype;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** What evolved abilities can do, as the catalog has it; what it does on a server is checked there. */
class VerbsTest {
    private final AbilityRegistry catalog = new AbilityRegistry().implementedOnly();
    private static Artifact item(EquipmentArchetype kind) {
        var item = new Artifact(new UUID(0, 1), kind);
        item.setArtifactStorageKey(ArtifactStorageKeys.create());
        item.setArtifactSeed(12L);
        return item;
    }
    private Sense.Acts acts() { return catalog.acts(); }

    @Test void theOwnersExamplesAreStartingAbilitiesAndReadAsWhatTheyAre() {
        var starters = catalog.starters().stream().map(starter -> starter.sense().encode()).toList();
        var bow = Sense.parse("on_projectile_apex tell target.do-hold-10 + target.do-view-10");
        assertTrue(starters.contains(bow.encode()));
        assertEquals("Zenith Halt and Gaze", bow.name(acts()));
        assertEquals("When your shot is at its highest: your shot (holds it where it is for 10 s, shows you the view from there for 10 s).", bow.explain(acts()));
        var spear = Sense.parse("on_strike tell target.do-push-over-2");
        assertTrue(starters.contains(spear.encode()));
        assertEquals("Striking Vault", spear.name(acts()));
        assertEquals("When you strike a creature: the creature you struck (vaults you over it).", spear.explain(acts()));
        var small = Sense.parse("on_worn tell holder.do-size-2-5");
        assertTrue(starters.contains(small.encode()));
        assertEquals("Mantle of Dwindling", small.name(acts()));
        assertEquals("While it is equipped: keeps you about 1 block tall.", small.explain(acts()));
        var tall = Sense.parse("on_worn tell holder.do-size-6-5");
        assertTrue(starters.contains(tall.encode()));
        assertEquals("Mantle of Towering", tall.name(acts()));
        assertEquals("While it is equipped: keeps you about 3 blocks tall.", tall.explain(acts()));
        // A player stands 1.8 blocks tall, so one block is 0.556 of that and three blocks 1.667.
        assertEquals("When you eat or drink: makes you about 3 blocks tall for 30 s.", Sense.parse("on_eat tell holder.do-size-6-30").explain(acts()));
        assertEquals("When you are hurt: whoever hurt you (makes it 56% of its size for 10 s).", Sense.parse("on_hurt tell target.do-size-2-10").explain(acts()));
    }

    @Test void everyStartingAbilityIsWellFormedAndBetweenThemTheyUseEverything() {
        var verbs = new TreeSet<String>(); var refills = new TreeSet<String>();
        for (var starter : catalog.starters()) {
            var sense = starter.sense();
            String program = sense.encode();
            assertEquals(sense, Sense.parse(program), program);
            assertTrue(obtuseloot.abilities.sense.SenseMutation.INPUTS.contains(sense.input()), program);
            assertFalse(sense.name(acts()).isBlank());
            assertTrue(sense.explain(acts()).endsWith("."), sense.explain(acts()));
            assertFalse(sense.explain(acts()).contains("no longer has"), sense.explain(acts()));
            if (sense.pace().by() instanceof Sense.Wait wait) refills.add(wait.away() ? "clock" : "play");
            if (sense.pace().by() instanceof Sense.Deed) refills.add("deed");
            for (var reading : sense.tell()) {
                assertNotNull(reading.act(), "a starting ability does things: " + program);
                var verb = catalog.verbs().get(reading.act());
                assertNotNull(verb, program);
                verbs.add(verb.name());
                assertEquals(verb.skill().settled(reading.args()), reading.args(), "every dial is set: " + program);
                assertTrue(verb.skill().can(reading.of(), sense.input()), "it may be done there: " + program);
                if (sense.input() == Sense.WORN) assertTrue(verb.skill().keeps() && Sense.self(reading.of()), program);
            }
        }
        assertEquals(catalog.verbs().all().stream().map(obtuseloot.abilities.verbs.Verb::name).collect(java.util.stream.Collectors.toCollection(TreeSet::new)), verbs, "every verb starts somewhere");
        assertEquals(Set.of("clock", "play", "deed"), refills);
        assertEquals(catalog.starters().size(), catalog.starters().stream().map(starter -> starter.sense().encode()).distinct().count());
        // The base abilities and these are what a new item can start with.
        assertTrue(catalog.registrations().size() + catalog.starters().size() >= 70, catalog.registrations().size() + " and " + catalog.starters().size());
    }

    /** An occasion has to belong to what the item is: only what shoots has shots, and only what is worn on the body is worn all the time. */
    @Test void anItemStartsOnlyWithWhatItsKindCanSetOff() {
        var inheritance = new AbilityInheritance(catalog);
        var drawn = new HashMap<EquipmentArchetype, Set<String>>();
        for (var kind : List.of(EquipmentArchetype.BOW, EquipmentArchetype.IRON_SPEAR, EquipmentArchetype.IRON_HELMET, EquipmentArchetype.IRON_SWORD,
                EquipmentArchetype.SHIELD, EquipmentArchetype.IRON_PICKAXE, EquipmentArchetype.TRIDENT))
            for (int seed = 0; seed < 600; seed++) for (var entry : inheritance.draw(item(kind), List.of(), 2, new Random(seed)))
                if (entry.sense() != null) drawn.computeIfAbsent(kind, made -> new TreeSet<>()).add(entry.sense().input() + " " + entry.sense().name(acts()));
        assertTrue(drawn.get(EquipmentArchetype.BOW).contains("ON_PROJECTILE_APEX Zenith Halt and Gaze"), drawn.get(EquipmentArchetype.BOW).toString());
        assertTrue(drawn.get(EquipmentArchetype.TRIDENT).contains("ON_PROJECTILE_APEX Zenith Halt and Gaze"));
        assertTrue(drawn.get(EquipmentArchetype.IRON_SPEAR).contains("ON_STRIKE Striking Vault"));
        assertTrue(drawn.get(EquipmentArchetype.TRIDENT).contains("ON_STRIKE Striking Vault"));
        assertFalse(drawn.get(EquipmentArchetype.IRON_SWORD).contains("ON_STRIKE Striking Vault"), "the vault starts on spears; other lines may come by it");
        assertTrue(drawn.get(EquipmentArchetype.IRON_HELMET).containsAll(Set.of("ON_WORN Mantle of Dwindling", "ON_WORN Mantle of Towering")));
        assertTrue(drawn.get(EquipmentArchetype.SHIELD).stream().anyMatch(name -> name.startsWith("ON_BLOCKED Warding")), drawn.get(EquipmentArchetype.SHIELD).toString());
        for (var entry : drawn.entrySet()) for (String name : entry.getValue()) {
            var occasion = AbilityTrigger.valueOf(name.substring(0, name.indexOf(' ')));
            assertTrue(AbilityActivationPolicy.fits(occasion, item(entry.getKey())), entry.getKey() + " " + name);
        }
        var bow = drawn.get(EquipmentArchetype.BOW).stream().map(name -> name.substring(0, name.indexOf(' '))).collect(java.util.stream.Collectors.toSet());
        assertFalse(bow.contains("ON_STRIKE") || bow.contains("ON_WORN") || bow.contains("ON_BLOCKED") || bow.contains("ON_HURT"), bow.toString());
        var helmet = drawn.get(EquipmentArchetype.IRON_HELMET).stream().map(name -> name.substring(0, name.indexOf(' '))).collect(java.util.stream.Collectors.toSet());
        assertFalse(helmet.contains("ON_STRIKE") || helmet.contains("ON_SHOOT") || helmet.contains("ON_BLOCK_INSPECT"), helmet.toString());
        assertTrue(helmet.contains("ON_HURT"));
    }

    /** A line that has a verb varies everything about it, and a line that has none never comes by one from nowhere. */
    @Test void aLineTurnsWhatItStartedWithIntoOtherThings() {
        var inheritance = new AbilityInheritance(catalog);
        var vault = StoredAbilities.entry(catalog.templateById(obtuseloot.abilities.effects.SenseEffect.ID), Sense.parse("on_strike tell target.do-push-over-2"));
        var seen = new TreeSet<String>(); var occasions = EnumSet.noneOf(AbilityTrigger.class); var paces = new TreeSet<String>();
        for (int line = 0; line < 30; line++) {
            var parent = item(EquipmentArchetype.IRON_SPEAR);
            parent.setAbilities(new StoredAbilities("test", List.of(vault)));
            var random = new Random(line);
            for (int birth = 0; birth < 150; birth++) {
                var child = item(EquipmentArchetype.IRON_SPEAR);
                child.setAbilities(inheritance.inherit(parent, child, random));
                for (var entry : child.getAbilities().entries()) if (entry.sense() != null) for (var reading : entry.sense().tell()) if ("push".equals(reading.act())) {
                    seen.add(String.join("-", reading.args()));
                    occasions.add(entry.sense().input());
                    paces.add(entry.sense().pace().charges() == 0 ? "shared" : entry.sense().pace().by() instanceof Sense.Deed ? "deed" : "wait");
                }
                parent = child;
            }
        }
        assertTrue(seen.size() > 12, "the way and how far both vary: " + seen);
        assertTrue(occasions.size() > 4, "and so does what sets it off: " + occasions);
        assertEquals(Set.of("shared", "deed", "wait"), paces);
        var plain = item(EquipmentArchetype.IRON_PICKAXE);
        plain.setAbilities(new StoredAbilities("test", List.of(StoredAbilities.entry(catalog.templateById(obtuseloot.abilities.effects.SenseEffect.ID),
                Sense.parse("on_world_scan tell holder/near:stone[]:8.where")))));
        var change = new obtuseloot.abilities.sense.SenseMutation(new Random(4), 0.5, List.of(), obtuseloot.abilities.sense.SenseMutation.INPUTS, catalog.skills(plain.getAbilities()));
        var sense = plain.getAbilities().entries().getFirst().sense();
        // A line that only finds and tells can come by any plain verb, and by nothing that only a base ability does.
        var gained = new TreeSet<String>();
        for (int birth = 0; birth < 2000; birth++) {
            sense = change.mutate(sense);
            for (var reading : sense.tell()) if (reading.act() != null) {
                assertNotNull(catalog.verbs().get(reading.act()), sense.encode());
                gained.add(reading.act());
            }
        }
        assertTrue(gained.size() >= 6, "most verbs turn up in a line that began with none: " + gained);
        // What only a click may ask for is found by lines too, and never stays in an ability that answers anything else.
        int benches = 0;
        for (int line = 0; line < 40; line++) {
            change = new obtuseloot.abilities.sense.SenseMutation(new Random(100 + line), 0.5, List.of(), obtuseloot.abilities.sense.SenseMutation.INPUTS, catalog.skills(plain.getAbilities()));
            sense = plain.getAbilities().entries().getFirst().sense();
            for (int birth = 0; birth < 400; birth++) {
                sense = change.mutate(sense);
                for (var reading : sense.tell()) if ("bench".equals(reading.act())) {
                    benches++;
                    assertTrue(Sense.click(sense.input()) && Sense.self(reading.of()), sense.encode());
                }
            }
        }
        assertTrue(benches > 0, "a bench turns up");
        // A world that cannot bring about what they do can leave them out.
        var without = new AbilityRegistry().withoutVerbs().implementedOnly();
        change = new obtuseloot.abilities.sense.SenseMutation(new Random(4), 0.5, List.of(), obtuseloot.abilities.sense.SenseMutation.INPUTS, without.skills(plain.getAbilities()));
        sense = plain.getAbilities().entries().getFirst().sense();
        for (int birth = 0; birth < 500; birth++) { sense = change.mutate(sense); assertFalse(sense.encode().contains(Sense.DO), sense.encode()); }
    }

    /** A founder's first evolved ability is one part drawn like any new part, so it may do something from the start. */
    @Test void aFoundersFirstPartMayDoSomething() {
        var inheritance = new AbilityInheritance(catalog);
        var sense = StoredAbilities.definition(StoredAbilities.entry(catalog.templateById(obtuseloot.abilities.effects.SenseEffect.ID)), catalog); // as the generator hands it over: chosen, not yet anything
        var random = new Random(9);
        var sword = new TreeSet<String>(); var helmet = new TreeSet<String>(); int telling = 0;
        // 2,400 births since round 18 (600 before): with nine acts that can be kept, 600 no longer drew every one of them for a helmet.
        for (int birth = 0; birth < 2400; birth++) {
            var held = inheritance.begin(sense, item(EquipmentArchetype.IRON_SWORD), random).sense();
            assertEquals(1, held.tell().size());
            if (held.tell().getFirst().act() == null) telling++; else sword.add(held.tell().getFirst().act());
            var worn = inheritance.begin(sense, item(EquipmentArchetype.IRON_HELMET), random).sense();
            if (worn.input() == Sense.WORN) helmet.add(worn.tell().getFirst().act());
        }
        assertTrue(sword.size() >= 6, "a sword's first part: " + sword);
        assertTrue(telling > 240, "and many still find and tell: " + telling);
        assertEquals(Set.of("give", "hush", "lantern", "reach", "show", "size", "sky", "tint", "trail", "vantage"), helmet, "what is worn keeps up what can be kept");
        // A review of round 17 found that an act which is done only on a click (a bench), drawn for another occasion, left
        // a plain reading of the holder alone in its place: an item whose first ability told its holder where they stand,
        // which is never told. Such a reading looks around the holder, as every plain reading of the holder does.
        int benches = 0;
        for (int birth = 0; birth < 6000; birth++) {
            var held = inheritance.begin(sense, item(EquipmentArchetype.IRON_PICKAXE), random).sense();
            var first = held.tell().getFirst();
            if ("bench".equals(first.act())) { benches++; assertTrue(Sense.click(held.input()), held.encode()); }
            assertFalse(bare(first), "a first ability that reads the holder alone tells nothing: " + held.encode());
            assertTrue(stands(held), "and whatever it does can be done on its occasion: " + held.encode());
        }
        assertTrue(benches > 0, "and a bench is among what a pickaxe may begin with");
    }
    private static boolean bare(Sense.Reading reading) {
        return reading.act() == null && reading.of().origin() == Sense.Origin.HOLDER && reading.of().steps().isEmpty() && !reading.property().equals(Sense.REMEMBER);
    }
    /** Whether every act of the sense can happen where it stands and on the occasion the sense answers. */
    private boolean stands(Sense sense) {
        for (var reading : sense.tell()) {
            if (reading.act() == null) continue;
            var skill = catalog.verbs().get(reading.act()) != null ? catalog.verbs().get(reading.act()).skill() : catalog.lender(reading.act()) == null ? null : catalog.lender(reading.act()).skill();
            if (skill == null || !skill.can(reading.of(), sense.input())) return false;
        }
        return true;
    }

    /**
     * A second review of round 17: the turn outward that the first review asked for was done after the act had been
     * settled and never settled again, so an item that held an ability whose act is done to a found thing (a
     * campfire lit) could begin a sense that names that act on a blow, where it can never be done. And it turned
     * readings beside the holder that had always been left where they were.
     */
    @Test void aNewPartNamesNoActThatCannotHappenAndABowIsOfferedNoBench() {
        var inheritance = new AbilityInheritance(catalog);
        var kindle = StoredAbilities.entry(catalog.templateById(catalog.lender("kindle").own().id()));
        assertEquals(Sense.Reach.FOUND, catalog.lender("kindle").effect().reach());
        int senses = 0, benches = 0, lit = 0;
        for (int seed = 0; seed < 2000; seed++) for (var entry : inheritance.draw(item(EquipmentArchetype.IRON_PICKAXE), List.of(kindle), 2, new Random(seed))) {
            if (entry.sense() == null) continue;
            senses++;
            assertTrue(stands(entry.sense()), entry.sense().encode());
        }
        assertTrue(senses > 30, senses + " senses");
        // The same beginning as that draw makes, many more times: the fault was in one new part of sixteen hundred.
        var pick = item(EquipmentArchetype.IRON_PICKAXE);
        var occasions = obtuseloot.abilities.sense.SenseMutation.INPUTS.stream().filter(input -> catalog.occasions().contains(input) && AbilityActivationPolicy.fits(input, pick)).toList();
        var begins = new obtuseloot.abilities.sense.SenseMutation(new Random(11), 0, List.of(), occasions, catalog.skills(new StoredAbilities("", List.of(kindle))));
        for (int birth = 0; birth < 60_000; birth++) {
            var begun = begins.begin();
            assertTrue(stands(begun), begun.encode());
            assertFalse(begun.tell().stream().anyMatch(VerbsTest::bare), begun.encode());
            if ("bench".equals(begun.tell().getFirst().act())) benches++;
            if ("kindle".equals(begun.tell().getFirst().act())) lit++;
        }
        assertTrue(benches > 0 && lit > 0, benches + " with a bench, " + lit + " that light a fire");

        // The game takes every right click with a bow, a crossbow, a trident, a spear or a shield to draw, load, aim
        // or raise it, so a bench could never open from one. It is not offered to them, and what a parent of another
        // kind had of it is no act of theirs: the reading that held it looks at something else.
        for (var kind : List.of(EquipmentArchetype.BOW, EquipmentArchetype.CROSSBOW, EquipmentArchetype.TRIDENT, EquipmentArchetype.IRON_SPEAR, EquipmentArchetype.SHIELD))
            assertFalse(AbilityActivationPolicy.asks(item(kind)), kind.toString());
        for (var kind : List.of(EquipmentArchetype.IRON_PICKAXE, EquipmentArchetype.IRON_SWORD, EquipmentArchetype.IRON_HELMET))
            assertTrue(AbilityActivationPolicy.asks(item(kind)), kind.toString());
        var bench = StoredAbilities.entry(catalog.templateById(obtuseloot.abilities.effects.SenseEffect.ID), Sense.parse("on_block_inspect tell holder.do-bench-loom"));
        java.util.function.Supplier<StoredAbilities> held = () -> new StoredAbilities("test", List.of(bench));
        int kept = 0;
        for (int seed = 0; seed < 600; seed++) {
            var parent = item(EquipmentArchetype.IRON_PICKAXE);
            parent.setAbilities(new StoredAbilities("test", List.of(bench)));
            for (var kind : List.of(EquipmentArchetype.BOW, EquipmentArchetype.SHIELD, EquipmentArchetype.IRON_SPEAR)) {
                var child = inheritance.inherit(parent, item(kind), new Random(seed));
                for (var entry : child.entries()) if (entry.sense() != null)
                    assertFalse(entry.sense().tell().stream().anyMatch(reading -> "bench".equals(reading.act())), kind + ": " + entry.sense().encode());
                // With no change drawn at all, which is most births: the reading that held the bench is a plain one, as
                // that of any act is which cannot stand where a child has it (a third review found the second fix had
                // changed that for every such act, and with it what every later draw of the birth gives).
                var settles = new obtuseloot.abilities.sense.SenseMutation(new Random(seed), 0, List.of(), List.of(AbilityTrigger.ON_BLOCK_INSPECT),
                        inheritance.skills(item(kind), parent.getAbilities()));
                var settled = settles.mutate(bench.sense());
                assertEquals("on_block_inspect", settled.encode().split(" ")[0]);
                assertTrue(stands(settled) && settled.tell().stream().noneMatch(reading -> reading.act() != null), kind + ": " + settled.encode());
                var left = settled.tell().getFirst().of();
                assertTrue(left.origin() == Sense.Origin.HOLDER && left.steps().isEmpty(), "and it stays where it was: only a new part is turned outward, " + settled.encode());
                // Nor any other act that is only ever asked for by a click: a starting ability with one (a camp, round 19)
                // was drawn for them until a review found that only new parts and inheritance were kept from it.
                for (var entry : inheritance.draw(item(kind), List.of(), 2, new Random(seed))) if (entry.sense() != null)
                    assertFalse(entry.sense().tell().stream().anyMatch(reading -> reading.act() != null && catalog.verbs().get(reading.act()) != null
                            && catalog.verbs().get(reading.act()).skill().reaches().equals(java.util.Set.of(Sense.Reach.ASKED))), kind + " drew " + entry.sense().encode());
                assertTrue(inheritance.skills(item(kind), parent.getAbilities()).stream().noneMatch(skill -> skill.name().equals("bench")), kind.toString());
            }
            var same = inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), new Random(seed));
            if (same.entries().stream().anyMatch(entry -> entry.sense() != null && entry.sense().tell().stream().anyMatch(reading -> "bench".equals(reading.act())))) kept++;
        }
        assertTrue(kept > 300, "a pickaxe's child keeps it: " + kept + " of 600");
        // A bow draws a bench about once in ten thousand new parts when it is offered one, so the draws above would
        // not notice. What begins a new part for an item is made in one place, and that is asked often enough.
        assertTrue(inheritance.skills(item(EquipmentArchetype.IRON_PICKAXE), held.get()).stream().anyMatch(skill -> skill.name().equals("bench")));
        int offered = 0;
        var forPick = inheritance.fresh(item(EquipmentArchetype.IRON_PICKAXE), List.of(), new Random(3));
        var forBow = inheritance.fresh(item(EquipmentArchetype.BOW), List.of(), new Random(3));
        var forShield = inheritance.fresh(item(EquipmentArchetype.SHIELD), List.of(), new Random(3));
        for (int birth = 0; birth < 150_000; birth++) {
            if ("bench".equals(forPick.begin().tell().getFirst().act())) offered++;
            assertNotEquals("bench", forBow.begin().tell().getFirst().act());
            assertNotEquals("bench", forShield.begin().tell().getFirst().act());
        }
        assertTrue(offered > 100, "a pickaxe begins with one often enough to show that the others would: " + offered);

        // And a sense whose occasion is no longer a click (here: the child cannot answer one): the bench goes.
        // Whatever else a birth changes, no act is left where it cannot happen.
        var moves = new obtuseloot.abilities.sense.SenseMutation(new Random(7), 0, List.of(), List.of(AbilityTrigger.ON_JUMP), catalog.skills(new StoredAbilities("test", List.of(bench))));
        for (int birth = 0; birth < 300; birth++) {
            var next = moves.mutate(bench.sense());
            assertEquals(AbilityTrigger.ON_JUMP, next.input());
            assertTrue(stands(next) && next.tell().stream().noneMatch(reading -> "bench".equals(reading.act())), next.encode());
        }
        var change = new obtuseloot.abilities.sense.SenseMutation(new Random(7), 0.5, List.of(), obtuseloot.abilities.sense.SenseMutation.INPUTS, catalog.skills(new StoredAbilities("test", List.of(bench))));
        int moved = 0;
        for (int birth = 0; birth < 3000; birth++) {
            var next = change.mutate(bench.sense());
            assertTrue(stands(next), next.encode());
            if (!Sense.click(next.input())) moved++;
        }
        assertTrue(moved > 50, "the occasion did change: " + moved);
    }

    /** A bow's commonest deed is an occasion of its own, about the creature and not about the shot. */
    @Test void aShotThatStrikesACreatureIsAnOccasionForWhatShoots() {
        var lift = Sense.parse("on_projectile_hit tell target.do-toss-up-3");
        assertEquals("When your shot strikes a creature: the creature your shot struck (throws it about 3 blocks up).", lift.explain(acts()));
        assertTrue(lift.name(acts()).startsWith("Marksman's "), lift.name(acts()));
        assertTrue(AbilityActivationPolicy.fits(AbilityTrigger.ON_PROJECTILE_HIT, item(EquipmentArchetype.BOW)));
        assertTrue(AbilityActivationPolicy.fits(AbilityTrigger.ON_PROJECTILE_HIT, item(EquipmentArchetype.TRIDENT)));
        assertFalse(AbilityActivationPolicy.fits(AbilityTrigger.ON_PROJECTILE_HIT, item(EquipmentArchetype.IRON_SWORD)));
        assertFalse(AbilityActivationPolicy.fits(AbilityTrigger.ON_PROJECTILE_HIT, item(EquipmentArchetype.IRON_HELMET)));
        // Nobody asked for it: what it does counts when the holder goes on to deal with the creature, not by happening.
        assertFalse(AbilityTrigger.ON_PROJECTILE_HIT.asked());
        assertTrue(AbilityTrigger.ON_ENTITY_INSPECT.asked());
        assertTrue(obtuseloot.abilities.sense.SenseMutation.INPUTS.contains(AbilityTrigger.ON_PROJECTILE_HIT));
        assertEquals(21, obtuseloot.abilities.sense.SenseMutation.INPUTS.size());
    }

    @Test void whatAnActCostsGrowsWithWhatItDoes() {
        var acts = acts();
        assertEquals(240, acts.ticks(Sense.parse("on_jump tell holder.do-hold-10").tell().getFirst()));
        assertEquals(300, acts.ticks(Sense.parse("on_projectile_apex tell target.do-view-10").tell().getFirst()));
        assertEquals(80, acts.ticks(Sense.parse("on_jump tell holder.do-push-up-2").tell().getFirst()));
        assertEquals(160, acts.ticks(Sense.parse("on_jump tell holder.do-push-up-6").tell().getFirst()));
        assertEquals(0, acts.ticks(Sense.parse("on_jump tell holder.do-show-flame-ring").tell().getFirst()));
        assertTrue(acts.show(Sense.parse("on_jump tell holder.do-show-flame-ring").tell().getFirst()));
        assertTrue(acts.show(Sense.parse("on_jump tell holder.do-sound-entity.cat.purr-10").tell().getFirst()));
        assertFalse(acts.show(Sense.parse("on_jump tell holder.do-push-up-2").tell().getFirst()));
        // The bow: itself, two parts, the hold and the view. Thirty seconds for ten of spectacle.
        assertEquals(600, Sense.parse("on_projectile_apex tell target.do-hold-10 + target.do-view-10").price(acts::ticks, acts::show));
        assertEquals(600, acts.pays(AbilityTrigger.ON_SLAY));
        assertEquals(40, acts.pays(AbilityTrigger.ON_BLOCK_BREAK));
        assertEquals("When you jump: throws you about 3 blocks up. Holds 3 charges; one returns after 5 s of play.",
                Sense.parse("on_jump holds 3 by play tell holder.do-push-up-3").explain(acts));
        assertEquals("When you strike a creature: the creature you struck (swaps your place with it). Holds 2 charges; one returns when you slay a creature.",
                Sense.parse("on_strike holds 2 by on_slay tell target.do-swap").explain(acts));
        assertEquals("While it is equipped: keeps night vision on you, keeps a halo of end rod about you. Only if you: time night.",
                Sense.parse("on_worn when holder.time is night tell holder.do-give-night_vision-5 + holder.do-show-end_rod-halo").explain(acts));
        // Round 11: eyes that go along with a shot or a creature, and a sky of one's own.
        assertEquals("When you shoot or throw: your shot (sends your eyes along with it for up to 8 s). Only if you: stance sneaking.",
                Sense.parse("on_shoot when holder.stance is sneaking tell target.do-follow-8").explain(acts));
        assertEquals("Hold it and right-click a creature: that creature (sends your eyes along with it for up to 10 s).",
                Sense.parse("on_entity_inspect tell target.do-follow-10").explain(acts));
        assertEquals(100 + 20 * 8, acts.ticks(Sense.parse("on_shoot tell target.do-follow-8").tell().getFirst()));
        assertEquals("While it is equipped: keeps the sky at noon for your eyes. Only if you: time night.",
                Sense.parse("on_worn when holder.time is night tell holder.do-sky-noon-60").explain(acts));
        assertEquals("When you start to sneak: shows you the sky as at dusk for 30 s.", Sense.parse("on_sneak tell holder.do-sky-dusk-30").explain(acts));
        // Round 14: another weight, ground that is slick underfoot, a longer reach for blocks, and sight that reddens at its edges.
        assertEquals("When you start to sneak: makes you a quarter of your weight for 8 s.", Sense.parse("on_sneak tell holder.do-weight-quarter-8").explain(acts));
        assertEquals("When you strike a creature: the creature you struck (makes it a quarter of its weight for 5 s).",
                Sense.parse("on_strike tell target.do-weight-quarter-5").explain(acts));
        assertEquals(100 + 20 * 8, acts.ticks(Sense.parse("on_sneak tell holder.do-weight-quarter-8").tell().getFirst()));
        assertEquals("When you strike a creature: the creature you struck (makes any ground as slick as ice under it for 6 s).",
                Sense.parse("on_strike tell target.do-slide-ice-6").explain(acts));
        assertEquals("When you start to sneak: makes any ground as slick as slime under you for 10 s.", Sense.parse("on_sneak tell holder.do-slide-slime-10").explain(acts));
        assertEquals("While it is equipped: lets your hands reach blocks 3 blocks further off.", Sense.parse("on_worn tell holder.do-reach-3-60").explain(acts));
        assertEquals("When you break a block: lets your hands reach blocks 4 blocks further off for 20 s.", Sense.parse("on_block_break tell holder.do-reach-4-20").explain(acts));
        assertEquals("While it is equipped: keeps the edges of your sight faintly red. Only if you: light below 1.",
                Sense.parse("on_worn when holder.light below 1 tell holder.do-tint-faint-10").explain(acts));
        assertEquals("When you are hurt: reddens the edges of your sight deeply for 5 s.", Sense.parse("on_hurt tell holder.do-tint-deep-5").explain(acts));
        // Round 12: going along with a shot, taking after a creature, and a tune of the item's own.
        assertEquals("When you shoot or throw: your shot (carries you along with it for up to 10 s). Only if you: health below 8.",
                Sense.parse("on_shoot when holder.health below 8 tell target.do-hitch-10").explain(acts));
        assertEquals(200 + 20 * 10, acts.ticks(Sense.parse("on_shoot tell target.do-hitch-10").tell().getFirst()));
        assertEquals("Hold it and right-click a creature: that creature (lets you take after it for 30 s).",
                Sense.parse("on_entity_inspect tell target.do-mimic-30").explain(acts));
        assertEquals(60 + 10 * 30, acts.ticks(Sense.parse("on_entity_inspect tell target.do-mimic-30").tell().getFirst()));
        assertEquals("When you slay a creature: plays its tune on a harp (1 3 5 6 8).", Sense.parse("on_slay tell holder.do-tune-harp-0-2-4-5-7").explain(acts));
        assertEquals(0, acts.ticks(Sense.parse("on_slay tell holder.do-tune-harp-0-2-4-5-7").tell().getFirst()), "a tune is only for show");
        assertEquals("Slayer's Harp Refrain", Sense.parse("on_slay tell holder.do-tune-harp-0-2-4-5-7").name(acts));
        assertEquals("Striking Flame Burst and Amethyst Block Call", Sense.parse("on_strike tell target.do-show-flame-burst + target.do-sound-block.amethyst_block.chime-12").name(acts));
        assertEquals("Maker's Cat Call", Sense.parse("on_craft tell holder.do-sound-entity.cat.purr-10").name(acts));
        // A base ability's act is still called by the ability's name, and costs what the ability costs.
        assertEquals("Hold it and right-click a block: that block (uses Kindle on it if it can).", Sense.parse("on_block_inspect tell target.do-kindle").explain(acts));
        assertTrue(acts.ticks(Sense.parse("on_block_inspect tell target.do-kindle").tell().getFirst()) > 0);
    }

    @Test void aThrowGetsWhereItShould() {
        for (double blocks : new double[] {1, 2, 3, 6}) {
            double speed = Motion.rise(blocks), height = 0;
            for (double rising = speed; rising > 0; rising = (rising - 0.08) * 0.98) height += rising;
            assertEquals(blocks, height, 0.1, "thrown up " + blocks);
        }
        assertEquals(0.42, Motion.rise(1.25), 0.02, "a jump is about a block and a quarter");
        // Over something two blocks tall and five blocks along: the highest point clears it, and the way down ends that far away.
        Vector thrown = Motion.arc(new Vector(1, 0, 0), 5, 3);
        double x = 0, y = 0, top = 0, vx = thrown.getX(), vy = thrown.getY();
        do { x += vx; y += vy; top = Math.max(top, y); vx *= 0.91; vy = (vy - 0.08) * 0.98; } while (y > 0);
        assertEquals(5, x, 0.6);
        assertTrue(top >= 3, "rose " + top);
        for (String shape : List.of("burst", "ring", "column", "halo", "spiral", "trail")) {
            var points = Motion.points(shape, 1.8, 7);
            assertTrue(points.size() >= 6 && points.size() <= 16, shape);
            for (var point : points) assertTrue(Math.abs(point.getX()) < 2 && point.getY() > -1 && point.getY() < 4 && Math.abs(point.getZ()) < 2, shape + " " + point);
        }
    }

    @Test void chargesComeBackByTheClockByPlayOrByADeed() {
        UUID holder = UUID.randomUUID(), other = UUID.randomUUID();
        long price = 200;
        var clock = new Sense.Pace(3, new Sense.Wait(true));
        var used = Charge.FULL.settled(clock, price, 1_000_000, 0, holder);
        assertEquals(3, used.left(clock));
        used = used.spent().spent();
        assertEquals(1, used.left(clock));
        // 200 ticks are ten seconds by the clock, whoever holds it and whether or not anyone is there.
        assertEquals(1, used.settled(clock, price, 1_009_000, 0, other).left(clock));
        assertEquals(2, used.settled(clock, price, 1_010_000, 0, other).left(clock));
        assertEquals(3, used.settled(clock, price, 1_500_000, 0, null).left(clock));
        assertEquals(0, used.spent().left(clock));
        // Play pays double and is somebody's: what another holder played before brings nothing back.
        var play = new Sense.Pace(2, new Sense.Wait(false));
        var played = Charge.FULL.settled(play, price, 0, 5000, holder).spent().spent();
        assertEquals(0, played.left(play));
        assertEquals(0, played.settled(play, price, 99_999_999, 5099, holder).left(play));
        assertEquals(1, played.settled(play, price, 0, 5100, holder).left(play));
        assertEquals(2, played.settled(play, price, 0, 5200, holder).left(play));
        var handed = played.settled(play, price, 0, 90_000, other);
        assertEquals(0, handed.left(play), "the new holder's play counts from now");
        assertEquals(1, handed.settled(play, price, 0, 90_100, other).left(play));
        // A deed pays what it is worth, and time brings nothing.
        var deed = new Sense.Pace(2, new Sense.Deed(AbilityTrigger.ON_SLAY, List.of()));
        var spent = Charge.FULL.spent().spent();
        assertEquals(0, spent.settled(deed, price, 99_999_999, 99_999, holder).left(deed));
        assertEquals(0, spent.paid(deed, 100, price).left(deed));
        assertEquals(1, spent.paid(deed, 100, price).paid(deed, 100, price).left(deed));
        assertEquals(2, spent.paid(deed, 600, price).left(deed), "never more than it holds");
        assertEquals(spent, Charge.parse(spent.encode()));
        assertEquals(handed, Charge.parse(handed.encode()));
        // An item keeps them, and they are saved with it.
        var item = item(EquipmentArchetype.BOW);
        assertEquals(Charge.FULL, item.abilityCharge("perception.sense#1"));
        item.setAbilityCharge("perception.sense#1", handed);
        var read = obtuseloot.persistence.ArtifactProfileCodec.decode(item.getArtifactStorageKey(), obtuseloot.persistence.ArtifactProfileCodec.encode(item));
        assertEquals(handed, read.abilityCharge("perception.sense#1"));
        item.keepAbilityCharges(id -> false);
        assertEquals(Charge.FULL, item.abilityCharge("perception.sense#1"));
    }
}
