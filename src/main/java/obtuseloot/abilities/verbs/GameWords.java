package obtuseloot.abilities.verbs;

import org.bukkit.Bukkit;
import org.bukkit.Registry;

import java.util.List;
import java.util.Set;

/**
 * The names the running game has for its particles, sounds and status effects. Whatever the game has can turn up in an
 * evolved ability, with a few kinds left out by rule and a few by name, each said below.
 */
public final class GameWords implements Verbs.Words {
    public static final GameWords LIVE = new GameWords();
    private GameWords() { }
    private List<String> particles, sounds, effects;
    /** A word has to be one an ability can be saved with and read back from. */
    private static boolean plain(String key) { return key.matches("[a-z0-9_.]+"); }

    /** Every particle that needs nothing said about it besides its name: no color, no block, no item. */
    @Override public List<String> particles() {
        if (particles == null) particles = read(List.of("cloud", "end_rod", "flame", "happy_villager", "note"), () -> Registry.PARTICLE_TYPE.stream()
                .filter(particle -> particle.getDataType() == Void.class).map(particle -> particle.getKey().getKey()).filter(GameWords::plain).sorted().toList());
        return particles;
    }
    /**
     * Every sound but those that go on and on: music, records and the background of a place. Whoever hears one hears it
     * from where the holder is, quieter than the game plays it.
     */
    @Override public List<String> sounds() {
        if (sounds == null) sounds = read(List.of("block.amethyst_block.chime", "block.note_block.chime", "entity.cat.purr"), () -> Registry.SOUND_EVENT.stream()
                .map(sound -> Registry.SOUND_EVENT.getKeyOrThrow(sound).getKey()).filter(GameWords::plain)
                .filter(key -> !key.startsWith("music") && !key.startsWith("ambient.") && !key.contains(".loop") && !key.contains("elytra.flying")).sorted().toList());
        return sounds;
    }
    /**
     * Left out by name: the effects that only add or take health, armor or damage, which the owner does not want as
     * abilities, and the omens, which start raids and trials.
     */
    private static final Set<String> NOT_GIVEN = Set.of("instant_health", "instant_damage", "regeneration", "poison", "wither", "strength", "weakness",
            "resistance", "absorption", "health_boost", "saturation", "bad_omen", "raid_omen", "trial_omen", "hero_of_the_village");
    @Override public List<String> effects() {
        if (effects == null) effects = read(List.of("glowing", "haste", "levitation", "night_vision", "slow_falling", "speed"), () -> Registry.MOB_EFFECT.stream()
                .filter(effect -> !effect.isInstant()).map(effect -> effect.getKey().getKey()).filter(GameWords::plain).filter(key -> !NOT_GIVEN.contains(key)).sorted().toList());
        return effects;
    }
    /** Where there is no game to ask, as in a test, a few names every version has stand in. */
    private static List<String> read(List<String> without, java.util.function.Supplier<List<String>> game) {
        if (Bukkit.getServer() == null) return without;
        try { var names = game.get(); return names.isEmpty() ? without : names; }
        catch (RuntimeException | LinkageError unreadable) { return without; }
    }
}
