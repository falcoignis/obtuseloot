package obtuseloot.abilities.verbs;

import com.destroystokyo.paper.ParticleBuilder;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

import obtuseloot.movement.Moved;
import obtuseloot.movement.Thrown;

/**
 * Everything a verb sets going that lasts: who hangs in the air, who looks from somewhere else, who is another size, what
 * glitters about whom. Each of them begins and ends where others can see it, ends by itself, and ends at once when a
 * player leaves or the plugin stops. What a stopped server could leave behind is written on the player or creature
 * itself and undone when they are next seen.
 *
 * <p>Nothing here decides whether something may be done; whoever calls has asked. Everything runs on the server thread.
 *
 * <p>A player is only ever moved in ways the game itself has and an anticheat can follow: a speed set once, a teleport,
 * the ability to fly, the game's own glide, size and effects. Each of them is {@link Moved marked}.
 */
public final class Stage implements Listener {
    private static Stage live;
    /** Null where there is no server, as in tests: then no verb can do anything. */
    public static Stage live() { return live; }

    private final Plugin plugin;
    private long now;
    /** What joins two things for a while has a keeper of its own, which begins and ends with this one. */
    private final Bonds bonds;
    /** So has what is done to a body in the air. */
    private final Aloft aloft;
    public Aloft aloft() { return aloft; }
    /** And what changes a body's own measures: its weight, its reach. */
    private final Measures measures;
    public Measures measures() { return measures; }
    /** And what is shown in small blocks and heads. */
    private final Images images;

    private Stage(Plugin plugin) {
        this.plugin = plugin; this.bonds = Bonds.start(server()); this.aloft = new Aloft(inTheAir()); this.measures = new Measures(measured()); this.images = Images.start(shownSmall());
    }
    public static Stage start(Plugin plugin) {
        if (live != null) live.stop();
        live = new Stage(plugin);
        Bukkit.getPluginManager().registerEvents(live, plugin);
        for (Player player : Bukkit.getOnlinePlayers()) live.seenAgain(player);
        return live;
    }
    public void stop() {
        bonds.stop();
        images.stop();
        for (var viewing : new ArrayList<>(views.values())) end(viewing, true);
        for (var ride : new ArrayList<>(hitched.values())) alight(ride, true);
        rode.clear(); tunes.clear();
        for (var hold : new ArrayList<>(holds.values())) release(hold);
        holds.clear();
        // Whoever was lighter is their own weight again, and what that still spared them is among the falls spared below.
        measures.stop();
        // Last, when everybody is where they will be left: nothing spares a fall once this has stopped.
        var spared = new java.util.LinkedHashMap<Player, Aloft.Spared>();
        soft.forEach((id, landing) -> { Player player = Bukkit.getPlayer(id); if (player != null) spared.put(player, landing.left(now)); });
        aloft.stop(spared);
        borders.clear(); borderSeen.clear();
        for (var body : bodies.values()) scale(body.entity, 1);
        bodies.clear(); auras.clear(); kept.clear(); soft.clear(); shots.clear(); trails.clear(); dives.clear();
        for (var notice : notices.values()) notice.bar.removeAll();
        notices.clear();
        org.bukkit.event.HandlerList.unregisterAll(this);
        if (live == this) live = null;
    }
    public void tick() {
        now++;
        sizes(); holds(); views(); hitches(); landings(); shots(); notices(); tunes(); borders();
        bonds.tick();
        aloft.tick();
        measures.tick();
        images.tick();
        if (now % 10 == 0) auras();
        if (now % 20 == 0) effects();
    }

    // ------------------------------------------------------------------ who sees and hears

    /** Whoever is near and may know the player is there. Nobody learns of a hidden player from what their item shows. */
    private static List<Player> audience(Player source, Location at) {
        var seen = new ArrayList<Player>();
        if (!source.isOnline() || !at.getWorld().equals(source.getWorld())) return seen;
        seen.add(source);
        if (source.isInvisible() || source.getGameMode() == GameMode.SPECTATOR) return seen;
        for (Player other : at.getWorld().getPlayers())
            if (other != source && other.canSee(source) && other.getLocation().distanceSquared(at) < 32 * 32) seen.add(other);
        return seen;
    }
    private static void puff(List<Player> seen, Location at, Particle particle, List<Vector> points) {
        if (seen.isEmpty()) return;
        for (Vector point : points) new ParticleBuilder(particle).location(at.clone().add(point)).count(1).offset(0, 0, 0).extra(0).receivers(seen).spawn();
    }
    private static void play(List<Player> heard, Location at, Sound sound, float pitch) {
        for (Player player : heard) player.playSound(at, sound, SoundCategory.PLAYERS, 0.6f, pitch);
    }
    /** A cue for something that begins or ends on a creature: seen and heard by whoever can see the one whose item did it. */
    private void cue(Entity about, Player source, Particle particle, String shape, Sound sound, float pitch) {
        var at = about.getLocation();
        var seen = source != null ? audience(source, at) : new ArrayList<>(at.getNearbyPlayers(32));
        puff(seen, at, particle, Motion.points(shape, about.getHeight(), now));
        play(seen, at, sound, pitch);
    }

    // ------------------------------------------------------------------ told at the top of the screen

    /**
     * What an item tells without having been asked stands at the top of the screen for a few seconds and runs out as it
     * goes. The line above the hotbar is left to changes of state: on many servers it always shows health or mana.
     */
    private static final int NOTICE = 100;
    private static final class Notice {
        final org.bukkit.boss.BossBar bar; long until;
        Notice(org.bukkit.boss.BossBar bar, long until) { this.bar = bar; this.until = until; }
    }
    private final Map<UUID, Notice> notices = new HashMap<>();
    /** A new line takes the place of the one that stands there. */
    public void notice(Player player, String text) {
        var notice = notices.get(player.getUniqueId());
        if (notice == null) {
            var bar = Bukkit.createBossBar(text, org.bukkit.boss.BarColor.WHITE, org.bukkit.boss.BarStyle.SOLID);
            bar.addPlayer(player);
            notices.put(player.getUniqueId(), new Notice(bar, now + NOTICE));
        } else { notice.bar.setTitle(text); notice.bar.setProgress(1); notice.until = now + NOTICE; }
    }
    /** The bar that stands for a creature's health at the top of a player's screen: one each. */
    private record Gauged(UUID of, net.kyori.adventure.bossbar.BossBar bar) { }
    private final Map<UUID, Gauged> gauges = new HashMap<>();
    private void notices() {
        if (notices.isEmpty() || now % 2 != 0) return;
        notices.values().removeIf(notice -> {
            long left = notice.until - now;
            if (left > 0 && !notice.bar.getPlayers().isEmpty()) { notice.bar.setProgress(Math.min(1, left / (double) NOTICE)); return false; }
            notice.bar.removeAll();
            return true;
        });
    }

    // ------------------------------------------------------------------ shows

    private final Map<String, Long> shown = new HashMap<>();
    private boolean often(Player source, String what, int ticks) {
        String key = source.getUniqueId() + what;
        Long last = shown.get(key);
        if (last != null && now - last < ticks) return true;
        if (shown.size() > 4096) shown.clear();
        shown.put(key, now);
        return false;
    }
    public void show(Player source, Location at, double tall, String particle, String shape) {
        var type = Registry.PARTICLE_TYPE.get(NamespacedKey.minecraft(particle));
        if (type == null || type.getDataType() != Void.class || often(source, "show:" + particle + shape, 5)) return;
        puff(audience(source, at), at, type, Motion.points(shape, tall, now));
    }
    public void sound(Player source, Location at, String sound, float pitch) {
        var type = Registry.SOUND_EVENT.get(NamespacedKey.minecraft(sound));
        if (type == null || often(source, "sound", 10)) return;
        play(audience(source, at), at, type, pitch);
    }
    /** A note every this many ticks. */
    private static final int BEAT = 4;
    private record Tune(Player source, Location at, Sound voice, int[] notes, long began) { }
    private final List<Tune> tunes = new ArrayList<>();
    /** {@code notes} in half steps above the lowest note the game plays; {@code at} null for a tune that goes with its holder. */
    public void tune(Player source, Location at, String voice, int[] notes) {
        var type = Registry.SOUND_EVENT.get(NamespacedKey.minecraft("block.note_block." + voice));
        if (type == null || notes.length == 0 || often(source, "tune", BEAT * notes.length + 20)) return;
        tunes.add(new Tune(source, at, type, notes.clone(), now));
    }
    /** Each note is heard where the tune is, and a note of the game's own rises there in the color of its pitch. */
    private void tunes() {
        for (var each = tunes.iterator(); each.hasNext(); ) {
            var tune = each.next();
            long gone = now - tune.began - 1;
            if (!tune.source.isOnline() || gone >= (long) BEAT * tune.notes.length) { each.remove(); continue; }
            if (gone < 0 || gone % BEAT != 0) continue;
            int half = Math.clamp(tune.notes[(int) (gone / BEAT)], 0, 24);
            var at = tune.at != null ? tune.at : tune.source.getLocation();
            var seen = audience(tune.source, at);
            play(seen, at, tune.voice, (float) Math.pow(2, (half - 12) / 12.0));
            var above = at.clone().add(0, (tune.at != null ? 1 : tune.source.getHeight()) + 0.4, 0);
            // With no count the game reads the first number as the note's color.
            for (Player viewer : seen) viewer.spawnParticle(Particle.NOTE, above, 0, half / 24.0, 0, 0, 1);
        }
    }
    private record Aura(String particle, String shape) { }
    private final Map<UUID, Set<Aura>> auras = new HashMap<>();
    /** At most this many shows are kept up about one player, whatever they wear. */
    private static final int AURAS = 4;
    public Runnable keepShow(Player player, String particle, String shape) {
        var aura = new Aura(particle, shape);
        UUID id = player.getUniqueId();
        auras.computeIfAbsent(id, made -> new java.util.LinkedHashSet<>()).add(aura);
        return () -> { var held = auras.get(id); if (held != null && held.remove(aura) && held.isEmpty()) auras.remove(id); };
    }
    private void auras() {
        for (var entry : auras.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) continue;
            int count = 0;
            for (var aura : entry.getValue()) {
                if (++count > AURAS) break;
                var type = Registry.PARTICLE_TYPE.get(NamespacedKey.minecraft(aura.particle));
                if (type != null && type.getDataType() == Void.class) puff(audience(player, player.getLocation()), player.getLocation(), type, Motion.points(aura.shape, player.getHeight(), now / 10));
            }
        }
    }

    // ------------------------------------------------------------------ status effects

    private static PotionEffectType effect(String name) { return Registry.MOB_EFFECT.get(NamespacedKey.minecraft(name)); }
    /** Not when the creature has it already for at least as long. */
    public boolean canGive(LivingEntity on, String name, int ticks) {
        var type = effect(name);
        if (type == null) return false;
        var held = on.getPotionEffect(type);
        return held == null || !held.isInfinite() && held.getDuration() < ticks;
    }
    /** Whether the game counts the effect as good for whoever has it. */
    public boolean helps(String name) {
        var type = effect(name);
        return type != null && type.getCategory() == org.bukkit.potion.PotionEffectTypeCategory.BENEFICIAL;
    }
    public void give(LivingEntity on, String name, int ticks) {
        var type = effect(name);
        if (type != null && on.isValid()) on.addPotionEffect(new PotionEffect(type, ticks, 0, false, true, true));
    }
    /** What a creature's kind is known for passes to the holder: the game's own effect, and a line of glyphs from it to them. */
    public void mimic(Player player, LivingEntity from, String effect, int ticks) {
        if (!player.isOnline() || player.isDead() || !from.isValid() || !from.getWorld().equals(player.getWorld())) return;
        give(player, effect, ticks);
        Location there = from.getLocation().add(0, from.getHeight() / 2, 0), here = player.getLocation().add(0, player.getHeight() / 2, 0);
        var along = here.toVector().subtract(there.toVector());
        int steps = (int) Math.clamp(Math.round(along.length() * 2), 1, LINE);
        var points = new ArrayList<Vector>();
        for (int step = 0; step <= steps; step++) points.add(along.clone().multiply(step / (double) steps));
        var seen = audience(player, here);
        puff(seen, there, Particle.ENCHANT, points);
        play(seen, here, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.4f);
    }
    private final Map<UUID, Set<String>> kept = new HashMap<>();
    /** A kept effect is given for a little while again and again, so that it wears off by itself whatever happens to the server. */
    private static final int KEPT_FOR = 400, RENEWED_BELOW = 260;
    public Runnable keepEffect(Player player, String name) {
        UUID id = player.getUniqueId();
        kept.computeIfAbsent(id, made -> new HashSet<>()).add(name);
        renew(player, name);
        return () -> {
            var held = kept.get(id);
            if (held == null || !held.remove(name)) return;
            if (held.isEmpty()) kept.remove(id);
            var type = effect(name);
            var current = type == null || !player.isOnline() ? null : player.getPotionEffect(type);
            // Only what this kept up is taken away: a potion the player drank lasts longer or is stronger.
            if (current != null && current.getAmplifier() == 0 && !current.isInfinite() && current.getDuration() <= KEPT_FOR && current.isAmbient()) player.removePotionEffect(type);
        };
    }
    private static void renew(Player player, String name) {
        var type = effect(name);
        if (type == null) return;
        var current = player.getPotionEffect(type);
        if (current == null || current.getAmplifier() == 0 && !current.isInfinite() && current.getDuration() < RENEWED_BELOW)
            player.addPotionEffect(new PotionEffect(type, KEPT_FOR, 0, true, false, true));
    }
    private void effects() {
        for (var entry : kept.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && !player.isDead()) for (String name : entry.getValue()) renew(player, name);
        }
    }

    // ------------------------------------------------------------------ size

    private static final NamespacedKey SIZE = new NamespacedKey("obtuseloot", "size");
    /** A change of size takes this many ticks, so that it is seen to happen. */
    private static final int EASE = 12;
    private static final class Body {
        final LivingEntity entity;
        double kept = 1, timed = 1, from = 1, goal = 1, shown = 1;
        long until = -1, began;
        Body(LivingEntity entity) { this.entity = entity; }
    }
    private final Map<UUID, Body> bodies = new HashMap<>();
    private static void scale(LivingEntity entity, double factor) {
        var attribute = entity.getAttribute(Attribute.SCALE);
        if (attribute == null) return;
        attribute.removeModifier(SIZE);
        if (Math.abs(factor - 1) > 1e-6) attribute.addTransientModifier(new AttributeModifier(SIZE, factor - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }
    private double shownSize(LivingEntity entity) { var body = bodies.get(entity.getUniqueId()); return body == null ? 1 : body.shown; }
    /** Whether the creature could be that many times its usual size where it stands. Shrinking always fits. */
    public boolean roomFor(LivingEntity entity, double factor) {
        if (entity.getAttribute(Attribute.SCALE) == null) return false;
        double ratio = factor / shownSize(entity);
        if (ratio <= 1) return true;
        var box = entity.getBoundingBox();
        double wide = box.getWidthX() * ratio / 2, edge = 0.02;
        var at = entity.getLocation();
        return !entity.wouldCollideUsing(new BoundingBox(at.getX() - wide + edge, box.getMinY() + edge, at.getZ() - wide + edge,
                at.getX() + wide - edge, box.getMinY() + box.getHeight() * ratio - edge, at.getZ() + wide - edge));
    }
    public void size(LivingEntity entity, double factor, long ticks) {
        var body = bodies.computeIfAbsent(entity.getUniqueId(), id -> new Body(entity));
        body.timed = factor; body.until = now + ticks;
    }
    public Runnable keepSize(Player player, double factor) {
        UUID id = player.getUniqueId();
        bodies.computeIfAbsent(id, made -> new Body(player)).kept = factor;
        return () -> { var body = bodies.get(id); if (body != null && body.kept == factor) body.kept = 1; };
    }
    private void sizes() {
        for (var each = bodies.values().iterator(); each.hasNext();) {
            var body = each.next();
            var entity = body.entity;
            if (!entity.isValid() || entity instanceof Player player && !player.isOnline()) { scale(entity, 1); each.remove(); continue; }
            if (body.until >= 0 && now >= body.until) body.until = -1;
            double want = body.until >= 0 ? body.timed : body.kept;
            // Growing waits for room, back to the usual size as well: nobody ends up inside a wall.
            if (want != body.goal && roomFor(entity, want)) {
                body.from = body.shown; body.goal = want; body.began = now;
                boolean grows = want > body.shown;
                // Another size is another reach and another stride: what the player does next is not what it was.
                if (entity instanceof Player player) Moved.mark(player, 40);
                cue(entity, entity instanceof Player player ? player : null, Particle.POOF, "burst",
                        grows ? Sound.ENTITY_PUFFER_FISH_BLOW_UP : Sound.ENTITY_PUFFER_FISH_BLOW_OUT, grows ? 0.8f : 1.3f);
            }
            if (body.shown != body.goal) {
                double done = Math.min(1, (now - body.began) / (double) EASE);
                body.shown = done >= 1 ? body.goal : body.from + (body.goal - body.from) * done * done * (3 - 2 * done);
                scale(entity, body.shown);
            } else if (body.goal == 1 && body.kept == 1 && body.until < 0) { scale(entity, 1); each.remove(); }
        }
    }

    // ------------------------------------------------------------------ holding still

    private static final NamespacedKey HELD = new NamespacedKey("obtuseloot", "held"), HOVER = new NamespacedKey("obtuseloot", "hover");
    /** How a player could fly before they were held: whether at all, whether they did, and how fast. */
    private record Flight(boolean allowed, boolean flying, float speed) {
        String written() { return allowed + ";" + flying + ";" + speed; }
        static Flight read(String written) {
            String[] parts = written.split(";");
            return new Flight(Boolean.parseBoolean(parts[0]), Boolean.parseBoolean(parts[1]), Float.parseFloat(parts[2]));
        }
        void restore(Player player) {
            player.setFlySpeed(speed);
            // Taking the ability away ends the flight with it.
            player.setAllowFlight(allowed);
            if (allowed) player.setFlying(flying);
        }
    }
    private record Hold(Entity entity, Vector velocity, boolean gravity, boolean ai, long until, Flight flight) { }
    private final Map<UUID, Hold> holds = new HashMap<>();
    public boolean holding(Entity entity) { return holds.containsKey(entity.getUniqueId()); }
    public void hold(Entity entity, long ticks) {
        if (!entity.isValid() || holding(entity)) return;
        // Asked again now: an ability that both glides and holds was weighed before either began.
        if (entity instanceof Player player) { if (!aloft.gliding(player)) hover(player, ticks); return; }
        boolean ai = entity instanceof LivingEntity living && living.hasAI();
        holds.put(entity.getUniqueId(), new Hold(entity, entity.getVelocity(), entity.hasGravity(), ai, now + ticks, null));
        // Written on the thing itself: should the server stop before it is let go, it is let go when it is next seen.
        entity.getPersistentDataContainer().set(HELD, PersistentDataType.BYTE, (byte) ((entity.hasGravity() ? 1 : 0) | (ai ? 2 : 0)));
        entity.setGravity(false);
        entity.setVelocity(new Vector());
        if (ai) ((LivingEntity) entity).setAI(false);
        cue(entity, owner(entity), Particle.END_ROD, "ring", Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f);
    }
    /**
     * A player hangs in the air as one who flies and does not move: the game's own way to stay up, which the player's
     * client and any anticheat know. Their weight is left alone, since a player without it floats in a way nothing
     * expects. They fly at no speed, so they stay where they are, and cannot stop flying until they are let go.
     */
    private void hover(Player player, long ticks) {
        var flight = new Flight(player.getAllowFlight(), player.isFlying(), player.getFlySpeed());
        holds.put(player.getUniqueId(), new Hold(player, new Vector(), true, false, now + ticks, flight));
        // Written on the player: should the server stop before they are let go, they are let go when they are next seen.
        player.getPersistentDataContainer().set(HOVER, PersistentDataType.STRING, flight.written());
        Moved.mark(player, (int) Math.min(Integer.MAX_VALUE - 20, ticks) + 20);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.setFlySpeed(0);
        player.setFallDistance(0);
        cue(player, player, Particle.END_ROD, "ring", Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f);
    }
    private static Player owner(Entity entity) {
        return entity instanceof Player player ? player : entity instanceof Projectile shot && shot.getShooter() instanceof Player shooter ? shooter : null;
    }
    private void holds() {
        for (var each = holds.values().iterator(); each.hasNext();) {
            var hold = each.next();
            var entity = hold.entity;
            if (!entity.isValid() || entity instanceof Player player && !player.isOnline()) {
                // A player who is only gone for the moment is given back how they flew. One who left was given it as they left.
                if (hold.flight != null && entity instanceof Player player && player.isOnline()) release(hold);
                each.remove(); continue;
            }
            if (now >= hold.until) { release(hold); each.remove(); continue; }
            if (entity instanceof Projectile) entity.setVelocity(new Vector());
            if ((hold.until - now) % 10 == 0) {
                var at = entity.getLocation();
                var owner = owner(entity);
                puff(owner != null ? audience(owner, at) : new ArrayList<>(at.getNearbyPlayers(32)), at, Particle.END_ROD, Motion.points("ring", entity.getHeight(), now));
            }
        }
    }
    private void release(Hold hold) {
        var entity = hold.entity;
        if (hold.flight != null && entity instanceof Player player) {
            hold.flight.restore(player);
            player.setFallDistance(0);
            player.getPersistentDataContainer().remove(HOVER);
            // They begin to fall from where they hung.
            Moved.mark(player, 20);
            if (player.isOnline()) cue(player, player, Particle.POOF, "burst", Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1.2f);
            return;
        }
        entity.setGravity(hold.gravity);
        if (hold.ai) ((LivingEntity) entity).setAI(true);
        // A shot goes on as it was going.
        if (entity instanceof Projectile) entity.setVelocity(hold.velocity);
        entity.setFallDistance(0);
        entity.getPersistentDataContainer().remove(HELD);
        if (entity.isValid()) cue(entity, owner(entity), Particle.POOF, "burst", Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1.2f);
    }
    /** After a stop nothing here saw coming. */
    private void letGo(Entity entity) {
        String hovered = entity instanceof Player ? entity.getPersistentDataContainer().get(HOVER, PersistentDataType.STRING) : null;
        if (hovered != null && !holding(entity)) {
            entity.getPersistentDataContainer().remove(HOVER);
            try { Flight.read(hovered).restore((Player) entity); }
            catch (RuntimeException unreadable) { plugin.getLogger().warning("Could not give " + entity.getName() + " back how they flew before they were held: " + unreadable); }
        }
        Byte was = entity.getPersistentDataContainer().get(HELD, PersistentDataType.BYTE);
        if (was == null || holding(entity)) return;
        entity.setGravity((was & 1) != 0);
        if ((was & 2) != 0 && entity instanceof LivingEntity living) living.setAI(true);
        entity.getPersistentDataContainer().remove(HELD);
    }
    @EventHandler public void onLoaded(org.bukkit.event.world.EntitiesLoadEvent event) { for (Entity entity : event.getEntities()) letGo(entity); }
    private boolean hovering(Player player) { var hold = holds.get(player.getUniqueId()); return hold != null && hold.flight != null; }
    /** Ends a player's hold at once: what they were before is given back before anything else changes it. */
    private void drop(Player player) {
        var hold = holds.get(player.getUniqueId());
        if (hold == null || hold.flight == null) return;
        holds.remove(player.getUniqueId());
        release(hold);
    }
    /**
     * A held player cannot stop flying, or the hold would be a fall. On the ground there is nothing to fall from, and
     * the game itself ends a flight there: refusing that would have the player's game and the server contradict each
     * other every tick.
     */
    @EventHandler(ignoreCancelled = true)
    public void onStopFlying(org.bukkit.event.player.PlayerToggleFlightEvent event) {
        if (!event.isFlying() && hovering(event.getPlayer()) && !event.getPlayer().isOnGround()) event.setCancelled(true);
    }
    /** Another world has its own rules for who flies there. */
    @EventHandler public void onWorldChanged(org.bukkit.event.player.PlayerChangedWorldEvent event) {
        drop(event.getPlayer()); bonds.ended(event.getPlayer()); bonds.elsewhere(event.getPlayer()); bonds.sightEnded(event.getPlayer()); aloft.gone(event.getPlayer()); measures.ended(event.getPlayer()); images.ended(event.getPlayer());
    }

    // ------------------------------------------------------------------ being thrown

    /**
     * A fall that is not to hurt: since when, up to how many blocks, and until when at the latest. The time runs only
     * while they move, so {@code until} is put off by every tick they are found where they were: a player whose
     * connection has gone silent hangs where the server last heard of them for half a minute before it lets them go,
     * and one who is back has to be shown the world again before their game begins to fall.
     */
    private record Landing(long since, double fall, long until, double x, double y, double z) {
        Landing(long since, double fall, long until) { this(since, fall, until, Double.NaN, Double.NaN, Double.NaN); }
        Landing(long since, double fall) { this(since, fall, since + Aloft.Server.SPARED_FOR); }
        /** As found this tick at that place. */
        Landing seen(Location at) {
            boolean still = at.getX() == x && at.getY() == y && at.getZ() == z;
            return new Landing(since, fall, until + (still ? 1 : 0), at.getX(), at.getY(), at.getZ());
        }
        Aloft.Spared left(long now) { return new Aloft.Spared(fall, until - now); }
    }
    private final Map<UUID, Landing> soft = new HashMap<>();
    /**
     * The player's fall does not hurt, up to that many blocks. One that was spared more already keeps the more: whoever
     * was let go of high up and is then thrown a little on the way down still has the whole way down before them.
     */
    private void spare(Player player, double fall) {
        spare(player, fall, Aloft.Server.SPARED_FOR);
    }
    private void spare(Player player, double fall, long ticks) {
        soft.merge(player.getUniqueId(), new Landing(now, fall, now + ticks), (old, fresh) -> new Landing(now, Math.max(old.fall, fresh.fall), Math.max(old.until, fresh.until)));
    }
    private final Map<UUID, Long> trails = new HashMap<>();
    /** Next tick, once the game has finished with the blow or the jump at hand. The fall this brings about does not hurt, up to {@code fall} blocks. */
    public void push(Player player, Vector velocity, double fall) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            // Thrown no faster than the server allows, and not right after another throw: then this one does not happen.
            if (!player.isOnline() || player.isDead() || Thrown.player(player, velocity) == null) return;
            player.setFallDistance(0);
            spare(player, fall);
            trails.put(player.getUniqueId(), now + 12);
            cue(player, player, Particle.CLOUD, "ring", Sound.ENTITY_BREEZE_JUMP, 1.1f);
        });
    }
    private record Dive(long since, Runnable landed) { }
    private final Map<UUID, Dive> dives = new HashMap<>();
    /** Straight down, now. The landing does not hurt however far the fall, and {@code landed} runs once they stand again. */
    public boolean dive(Player player, Vector down, Runnable landed) {
        if (!player.isOnline() || player.isDead() || Thrown.player(player, down) == null) return false;
        spare(player, 512);
        dives.put(player.getUniqueId(), new Dive(now, landed));
        trails.put(player.getUniqueId(), now + 12);
        cue(player, player, Particle.CLOUD, "ring", Sound.ENTITY_BREEZE_JUMP, 0.7f);
        return true;
    }
    public void toss(Entity thrown, Vector velocity) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!thrown.isValid() || !Thrown.entity(thrown, velocity)) return;
            cue(thrown, owner(thrown), Particle.CLOUD, "ring", Sound.ENTITY_BREEZE_SHOOT, 0.9f);
        });
    }
    private void landings() {
        for (var each = dives.entrySet().iterator(); each.hasNext();) {
            var entry = each.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            long fallen = now - entry.getValue().since;
            // One who never lands, in water or in the void, has slammed nothing.
            if (player == null || player.isDead() || fallen > 200) { each.remove(); continue; }
            if (fallen < 2 || !player.isOnGround()) continue;
            each.remove();
            entry.getValue().landed.run();
        }
        soft.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) return true;
            var landing = entry.getValue().seen(player.getLocation());
            entry.setValue(landing);
            return now > landing.until || now - landing.since > 10 && down(player);
        });
        trails.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || now > entry.getValue()) return true;
            puff(audience(player, player.getLocation()), player.getLocation(), Particle.CLOUD, Motion.points("trail", player.getHeight(), now));
            return false;
        });
    }
    /**
     * Whether the player is down: standing, with no fall behind them, on something that is there. The server's note
     * that they stand is not enough. It sets it from what their game says and also from a step it tries for them
     * each tick with a speed of its own, which grows while their game is silent; so one who hangs up to four blocks
     * above a ledge reads as standing after a few seconds. The world is asked what is under their feet.
     */
    private static boolean down(Player player) {
        return player.isOnGround() && player.getFallDistance() == 0 && player.wouldCollideUsing(player.getBoundingBox().shift(0, -0.05, 0));
    }
    /**
     * A block its breaker sees as glass is itself again the moment they begin on it, whether or not they may break it:
     * their game would break glass, and the server what is really there.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockBegun(org.bukkit.event.block.BlockDamageEvent event) {
        bonds.touched(event.getPlayer(), event.getBlock().getLocation());
        digging.put(event.getPlayer().getUniqueId(), event.getBlock().getLocation());
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockLeft(org.bukkit.event.block.BlockDamageAbortEvent event) { digging.remove(event.getPlayer().getUniqueId()); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockBroken(org.bukkit.event.block.BlockBreakEvent event) {
        // A question of ours about a block somebody might take away: nobody touched anything.
        if (obtuseloot.protection.Questions.asked(event)) return;
        bonds.touched(event.getPlayer(), event.getBlock().getLocation());
        // Only the block they were breaking: a break the server finishes late, or one another plugin asks about, is of another block.
        digging.remove(event.getPlayer().getUniqueId(), event.getBlock().getLocation());
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.LOW)
    public void onLanding(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL || !(event.getEntity() instanceof Player player)) return;
        var landing = soft.remove(player.getUniqueId());
        if (landing != null && player.getFallDistance() <= landing.fall) event.setCancelled(true);
    }

    // ------------------------------------------------------------------ in the air

    /** Whether a glide could begin: see {@link Aloft#mayGlide}. Whoever hangs, rides a shot or looks from elsewhere is not theirs to move. */
    public boolean maySoar(Player player, boolean leaving) {
        return !hitched(player) && !viewing(player) && !hovering(player) && aloft.mayGlide(player, leaving);
    }
    /** The player glides as on wings for that long, if they still may: what else the same ability does may have begun first. */
    public void soar(Player player, long ticks, boolean leaving) {
        if (maySoar(player, leaving)) aloft.glide(player, ticks);
    }
    /**
     * The game folds the glide of whoever has no wings, every tick, and asks first. A glide of ours is kept up for as
     * long as {@link Aloft} has it; when it is over the game is let fold it, which it does on the next tick.
     */
    @EventHandler(ignoreCancelled = true)
    public void onFold(org.bukkit.event.entity.EntityToggleGlideEvent event) {
        if (!event.isGliding() && event.getEntity() instanceof Player player && aloft.keeps(player)) event.setCancelled(true);
    }
    /**
     * After everybody else: a fall that was spared already ({@link #onLanding}) or that another plugin refuses, as a
     * guard does where falls are not to hurt, is no hard landing and spends no spring.
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void onSpring(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player player
                && aloft.lands(player, player.getFallDistance())) event.setCancelled(true);
    }
    /**
     * Whether this hurt is a landing a spring of the player's waits for. A ward is not spent on it, nor spoken of: if
     * nobody refuses the fall before then, the spring takes it whole.
     */
    public boolean springs(EntityDamageEvent event) {
        return event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player player && aloft.sprung(player) > 0;
    }
    private record AirLook(Particle particle, String shape, Sound sound, float pitch) { }
    private static AirLook look(Aloft.Cue cue) {
        return switch (cue) {
            case SPREAD -> new AirLook(Particle.CLOUD, "ring", Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1.2f);
            case FOLDED -> new AirLook(Particle.POOF, "burst", Sound.ENTITY_PHANTOM_FLAP, 0.8f);
            case COILED -> new AirLook(Particle.ITEM_SLIME, "ring", Sound.BLOCK_SLIME_BLOCK_PLACE, 1.2f);
            case SPRUNG -> new AirLook(Particle.ITEM_SLIME, "burst", Sound.ENTITY_SLIME_JUMP, 1.0f);
            case SETTLED -> new AirLook(Particle.POOF, "burst", Sound.BLOCK_SLIME_BLOCK_FALL, 0.8f);
        };
    }
    private Aloft.Server inTheAir() {
        return new Aloft.Server() {
            @Override public void cue(Player source, Location at, Aloft.Cue cue, double tall) {
                var look = look(cue);
                var seen = audience(source, at);
                puff(seen, at, look.particle, Motion.points(look.shape, tall, now));
                play(seen, at, look.sound, look.pitch);
            }
            @Override public void spark(Player source, Location at) { puff(audience(source, at), at, Particle.CLOUD, List.of(new Vector())); }
            @Override public boolean grounded(Player player) { return player.isOnGround(); }
            @Override public boolean caught(Player player) { return player.isInWater() || player.isInLava() || player.isClimbing(); }
            @Override public void spread(Player player) { player.setGliding(true); }
            @Override public void toss(Player player, double speed, double spared) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline() || player.isDead() || Thrown.player(player, new Vector(0, speed, 0)) == null) return;
                    player.setFallDistance(0);
                    if (spared > 0) spare(player, spared);
                    trails.put(player.getUniqueId(), now + 8);
                });
            }
            @Override public void spare(Player player, double fall) { Stage.this.spare(player, fall); }
            @Override public void moved(Player player, int ticks) { Moved.mark(player, ticks); }
            @Override public boolean away(Player player) { return views.containsKey(player.getUniqueId()); }
            @Override public boolean down(Player player) { return Stage.this.down(player); }
            @Override public void owe(Player player, double fall, long ticks) { player.getPersistentDataContainer().set(SPARED, PersistentDataType.STRING, fall + ";" + ticks); }
        };
    }

    // ------------------------------------------------------------------ shown in small blocks and heads

    /** What was lost is known only for certain once every plugin has had its say. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockLost(org.bukkit.event.block.BlockBreakEvent event) {
        if (obtuseloot.protection.Questions.asked(event)) return;
        images.broke(event.getPlayer(), event.getBlock().getLocation(), event.getBlock().getBlockData());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlast(org.bukkit.event.entity.EntityExplodeEvent event) { if (destroys(event.getExplosionResult())) images.blast(event.getLocation(), event.blockList()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBlast(org.bukkit.event.block.BlockExplodeEvent event) { if (destroys(event.getExplosionResult())) images.blast(event.getBlock().getLocation(), event.blockList()); }
    /** A gust of wind only rings the bells and swings the doors it meets. */
    private static boolean destroys(org.bukkit.ExplosionResult result) { return result == org.bukkit.ExplosionResult.DESTROY || result == org.bukkit.ExplosionResult.DESTROY_WITH_DECAY; }

    private record ImageLook(Particle particle, String shape, Sound sound, float pitch) { }
    private static ImageLook look(Images.Cue cue) {
        return switch (cue) {
            case GHOST -> new ImageLook(Particle.SOUL, "ring", Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.4f);
            case GHOST_OVER -> new ImageLook(Particle.SOUL, "halo", Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.8f);
            case MODEL -> new ImageLook(Particle.END_ROD, "ring", Sound.ITEM_BOOK_PAGE_TURN, 0.8f);
            case MODEL_OVER -> new ImageLook(Particle.POOF, "ring", Sound.ITEM_BOOK_PAGE_TURN, 0.6f);
            case RUINS -> new ImageLook(Particle.END_ROD, "ring", Sound.BLOCK_DECORATED_POT_INSERT, 0.8f);
            case RUINS_OVER -> new ImageLook(Particle.POOF, "ring", Sound.BLOCK_DECORATED_POT_INSERT_FAIL, 0.8f);
            case MENDED -> new ImageLook(Particle.WAX_ON, "halo", Sound.BLOCK_NOTE_BLOCK_CHIME, 1.6f);
        };
    }
    private static final org.bukkit.entity.Display.Brightness BRIGHT = new org.bukkit.entity.Display.Brightness(15, 15);
    private static final org.bukkit.Color GHOSTLY = org.bukkit.Color.fromRGB(0xBFE9FF);
    /** A head shown as an item reaches from half a block under where it is put up to there. So much higher, and its eyes are where a player's would be. */
    private static final double EYES = 0.28;
    private static org.bukkit.util.Transformation filling(Images.Box box) {
        return new org.bukkit.util.Transformation(new org.joml.Vector3f((float) box.x(), (float) box.y(), (float) box.z()), new org.joml.Quaternionf(),
                new org.joml.Vector3f((float) box.wide(), (float) box.tall(), (float) box.deep()), new org.joml.Quaternionf());
    }
    /** The game draws an item that is shown so turned about: a head would look back, and is turned again. */
    private static org.bukkit.util.Transformation head(double x, double y, double z, double size, float yaw) {
        return new org.bukkit.util.Transformation(new org.joml.Vector3f((float) x, (float) y, (float) z), new org.joml.Quaternionf().rotateY((float) (Math.PI - Math.toRadians(yaw))),
                new org.joml.Vector3f((float) size), new org.joml.Quaternionf());
    }
    /**
     * The profile is put on the item itself and not through its meta: that asks Mojang for the skin of whoever has none,
     * every time and with a warning in the log, and whoever joined a server that does not ask Mojang has none.
     */
    private static ItemStack headOf(Player player) {
        var head = new ItemStack(Material.PLAYER_HEAD);
        head.setData(io.papermc.paper.datacomponent.DataComponentTypes.PROFILE, io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
        return head;
    }
    /** Not saved, seen by nobody who is not shown it, and lit as by day. */
    private static void plain(org.bukkit.entity.Display made) {
        made.setPersistent(false); made.setVisibleByDefault(false); made.setInvulnerable(true); made.setGravity(false); made.setSilent(true);
        made.setBrightness(BRIGHT);
    }
    private static <T extends Entity> T there(T made) {
        if (made.isValid()) return made;
        made.remove();
        return null;
    }
    private static boolean awake(Location at) { return at.getWorld() != null && at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4); }
    /** Water plants stand in water and nowhere else. */
    private static final java.util.Set<Material> SEA = java.util.EnumSet.of(Material.WATER, Material.KELP, Material.KELP_PLANT, Material.SEAGRASS, Material.TALL_SEAGRASS, Material.BUBBLE_COLUMN);
    /** How far down from the highest thing in a column its top is looked for: past barriers, grass, torches and the like. */
    private static final int DOWN = 128;
    /**
     * The top of that column as a model shows it: the topmost block that covers what is under it, as a whole block of its
     * kind, and never what it covers, which may be somebody's secret. No display shows water or lava, so ice and magma
     * stand for them. Null where the world is asleep or there is no ground.
     */
    private static Images.Top top(World world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return null;
        int y = world.getHighestBlockYAt(x, z, org.bukkit.HeightMap.WORLD_SURFACE), least = Math.max(world.getMinHeight(), y - DOWN);
        for (; y >= least; y--) {
            var block = world.getBlockAt(x, y, z);
            if (!covers(block)) continue;
            var look = seen(block);
            // Thin snow, a carpet or a plate is as high as what it lies on. A trapdoor under the top of its place is not.
            var box = block.getBoundingBox();
            boolean thin = box.getHeight() > 0 && box.getMaxY() - y < 0.5 && look != Material.BLUE_ICE;
            // By its kind alone, so that neighbours that differ in nothing one could see are one piece.
            return new Images.Top(thin ? y - 1 : y, look.createBlockData());
        }
        return null;
    }
    /** What stops one or holds water or lava, as the game's own map of heights has it, and what does not and still hides what is under it. Nobody sees a barrier, but the water in one. */
    private static boolean covers(org.bukkit.block.Block block) {
        var type = block.getType();
        if (type.isAir()) return false;
        if (type == Material.BARRIER) return soaked(block);
        return block.isSolid() || block.isLiquid() || SEA.contains(type) || COVERS.contains(type) || type.name().endsWith("_CARPET") || soaked(block);
    }
    private static final java.util.Set<Material> COVERS = java.util.EnumSet.of(Material.POWDER_SNOW, Material.SNOW, Material.REPEATER, Material.COMPARATOR,
            Material.SCAFFOLDING, Material.AZALEA, Material.FLOWERING_AZALEA);
    private static boolean soaked(org.bukkit.block.Block block) { return block.getBlockData() instanceof org.bukkit.block.data.Waterlogged soaked && soaked.isWaterlogged(); }
    private static Material seen(org.bukkit.block.Block block) {
        var type = block.getType();
        if (type == Material.LAVA) return Material.MAGMA_BLOCK;
        if (type == Material.BARRIER) return Material.BLUE_ICE;
        if (type.isOccluding() || org.bukkit.Tag.LEAVES.isTagged(type)) return type;
        if (SEA.contains(type) || soaked(block)) return Material.BLUE_ICE;
        // By its kind alone a wall is a post, two slabs are one, and eight layers of snow are one layer.
        var whole = whole(type);
        if (whole != null) return whole;
        // Glass, farmland, a path, a chest: what nearly fills its place is shown as it is.
        var box = block.getBoundingBox();
        return Math.min(box.getWidthX(), box.getWidthZ()) > 0.85 && box.getHeight() > 0.85 ? type : Material.STONE;
    }
    private static final java.util.Map<Material, java.util.Optional<Material>> WHOLE = new java.util.EnumMap<>(Material.class);
    /** The whole block that slabs, walls, panes, doors and the like are made of; null for what is not made of one. */
    private static Material whole(Material part) {
        return WHOLE.computeIfAbsent(part, kind -> {
            switch (kind) {
                case SNOW, POWDER_SNOW: return java.util.Optional.of(Material.SNOW_BLOCK);
                case BAMBOO: return java.util.Optional.of(Material.BAMBOO_BLOCK);
                case POINTED_DRIPSTONE: return java.util.Optional.of(Material.DRIPSTONE_BLOCK);
                case PETRIFIED_OAK_SLAB: return java.util.Optional.of(Material.OAK_PLANKS);
                default: break;
            }
            for (String end : List.of("_SLAB", "_STAIRS", "_WALL", "_FENCE", "_FENCE_GATE", "_CARPET", "_PANE", "_BARS", "_BED", "_TRAPDOOR", "_DOOR", "_PRESSURE_PLATE")) {
                if (!kind.name().endsWith(end)) continue;
                String of = kind.name().substring(0, kind.name().length() - end.length());
                for (String name : List.of(of, of + "S", of + "_PLANKS", of + "_BLOCK", of + "_WOOL")) {
                    var whole = Material.getMaterial(name);
                    if (whole != null && whole.isBlock() && (whole.isOccluding() || end.equals("_PANE"))) return java.util.Optional.of(whole);
                }
                return java.util.Optional.of(Material.STONE);
            }
            return java.util.Optional.empty();
        }).orElse(null);
    }
    private Images.Server shownSmall() {
        return new Images.Server() {
            @Override public void cue(Player source, Location at, Images.Cue cue, double tall) {
                var look = look(cue);
                // An image that goes because its block is back is seen by its holder alone, and so is that it goes.
                var seen = cue == Images.Cue.MENDED ? List.of(source) : audience(source, at);
                puff(seen, at, look.particle, Motion.points(look.shape, tall, now));
                play(seen, at, look.sound, look.pitch);
            }
            @Override public void wisp(Player viewer, Location at) { puff(List.of(viewer), at, Particle.SOUL, List.of(new Vector(0, -0.6, 0), new Vector(0, -1.1, 0))); }
            @Override public java.util.Collection<? extends Player> players() { return Bukkit.getOnlinePlayers(); }
            @Override public java.util.Collection<Player> near(Player source, Location at) { return audience(source, at); }
            @Override public boolean retraces(Player player) { return has(player, ".do-ghost-"); }
            @Override public boolean away(Player player) { return views.containsKey(player.getUniqueId()); }
            @Override public boolean open(Location at) {
                if (!awake(at)) return false;
                var block = at.getBlock();
                return block.getType().isAir() || block.isReplaceable();
            }
            @Override public boolean solid(org.bukkit.block.data.BlockData look) { return look.getMaterial().isSolid() && look.getMaterial() != Material.BARRIER; }
            @Override public boolean clear(Location at) {
                if (!awake(at)) return false;
                // A carpet, thin snow or a slab ends below it.
                var block = at.getBlock();
                return block.isPassable() || block.getBoundingBox().getMaxY() <= at.getY();
            }
            @Override public Entity ghost(Player of, Location eyes) {
                return !awake(eyes) ? null : there(eyes.getWorld().spawn(eyes, ItemDisplay.class, made -> {
                    plain(made);
                    made.setItemStack(headOf(of));
                    made.setTransformation(head(0, EYES, 0, 1, 0));
                    made.setTeleportDuration(Images.EVERY);
                    // A game that is told to draw things only near by would leave out the far end of the way.
                    made.setViewRange(2);
                    made.setGlowing(true); made.setGlowColorOverride(GHOSTLY);
                }));
            }
            @Override public boolean glide(Entity ghost, Location eyes) { return ghost.isValid() && awake(eyes) && ghost.teleport(eyes); }
            @Override public Images.Top[][] land(Location middle, int far) {
                World world = middle.getWorld();
                // Under a ceiling the top of the land is the ceiling.
                if (world.hasCeiling()) return null;
                var land = new Images.Top[Images.CELLS][Images.CELLS];
                double step = 2.0 * far / Images.CELLS;
                for (int x = 0; x < Images.CELLS; x++) for (int z = 0; z < Images.CELLS; z++)
                    land[x][z] = top(world, (int) Math.floor(middle.getX() - far + (x + 0.5) * step), (int) Math.floor(middle.getZ() - far + (z + 0.5) * step));
                return land;
            }
            @Override public Entity piece(Location at, org.bukkit.block.data.BlockData look, Images.Box box) {
                // Turned as the world is, whichever way its holder looks, so that north on it is north.
                var place = new Location(at.getWorld(), at.getX(), at.getY(), at.getZ());
                return !awake(place) ? null : there(place.getWorld().spawn(place, org.bukkit.entity.BlockDisplay.class, made -> { plain(made); made.setBlock(look); made.setTransformation(filling(box)); }));
            }
            @Override public void shape(Entity piece, Images.Box box, int ticks) {
                if (!(piece instanceof org.bukkit.entity.Display shown) || !shown.isValid()) return;
                shown.setInterpolationDelay(0); shown.setInterpolationDuration(ticks); shown.setTransformation(filling(box));
            }
            @Override public Entity figure(Player of, Location at, double x, double y, double z, double size) {
                var place = new Location(at.getWorld(), at.getX(), at.getY(), at.getZ());
                return !awake(place) ? null : there(place.getWorld().spawn(place, ItemDisplay.class, made -> { plain(made); made.setItemStack(headOf(of)); made.setTransformation(head(x, y + size / 2, z, size, of.getYaw())); }));
            }
            @Override public void place(Entity figure, Player of, double x, double y, double z, double size, int ticks) {
                if (!(figure instanceof org.bukkit.entity.Display shown) || !shown.isValid()) return;
                shown.setInterpolationDelay(0); shown.setInterpolationDuration(ticks); shown.setTransformation(head(x, y + size / 2, z, size, of.getYaw()));
            }
            @Override public void show(Player viewer, Entity thing) { if (viewer.isOnline()) viewer.showEntity(plugin, thing); }
            @Override public void hide(Player viewer, Entity thing) { if (viewer.isOnline()) viewer.hideEntity(plugin, thing); }
            @Override public void remove(Entity thing) { thing.remove(); }
        };
    }

    // ------------------------------------------------------------------ a body's own measures

    private static final NamespacedKey WEIGHT = new NamespacedKey("obtuseloot", "weight"), REACH = new NamespacedKey("obtuseloot", "reach"),
            GRIP = new NamespacedKey("obtuseloot", "grip"), STRIDE = new NamespacedKey("obtuseloot", "stride"), CAMERA = new NamespacedKey("obtuseloot", "view"), UNHURT = new NamespacedKey("obtuseloot", "light_fall");
    /** Which of the game's numbers each measure is. */
    private static Attribute attribute(Measures.Kind kind) {
        return switch (kind) { case WEIGHT -> Attribute.GRAVITY; case REACH -> Attribute.BLOCK_INTERACTION_RANGE; case GRIP -> Attribute.FRICTION_MODIFIER; case STRIDE -> Attribute.STEP_HEIGHT; case VIEW -> Attribute.CAMERA_DISTANCE; };
    }
    /** The game's measure, with only what this plugin added to it ever taken away: whatever else changes it stays. */
    private static void measure(LivingEntity body, Measures.Kind kind, double value) {
        var attribute = body.getAttribute(attribute(kind));
        if (attribute == null) return;
        var key = switch (kind) { case WEIGHT -> WEIGHT; case REACH -> REACH; case GRIP -> GRIP; case STRIDE -> STRIDE; case VIEW -> CAMERA; };
        attribute.removeModifier(key);
        if (Math.abs(value - kind.own) <= 1e-6) return;
        // A reach, a stride and a view are so many blocks more; a weight and a hold on the ground are so many times what they were.
        attribute.addTransientModifier(kind == Measures.Kind.REACH || kind == Measures.Kind.STRIDE || kind == Measures.Kind.VIEW ? new AttributeModifier(key, value, AttributeModifier.Operation.ADD_NUMBER)
                : new AttributeModifier(key, value - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }
    /** Falls that do not hurt are the game's own measure too: how much of a fall's harm a body takes. */
    private static void unhurt(LivingEntity body, boolean on) {
        var attribute = body.getAttribute(Attribute.FALL_DAMAGE_MULTIPLIER);
        if (attribute == null) return;
        attribute.removeModifier(UNHURT);
        if (on) attribute.addTransientModifier(new AttributeModifier(UNHURT, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }
    private record MeasureLook(Particle particle, String shape, Sound sound, float pitch) { }
    private static MeasureLook look(Measures.Cue cue) {
        return switch (cue) {
            case LIGHT -> new MeasureLook(Particle.END_ROD, "spiral", Sound.ENTITY_BREEZE_JUMP, 1.3f);
            case HEAVY -> new MeasureLook(Particle.ASH, "column", Sound.BLOCK_ANVIL_LAND, 0.6f);
            case WEIGHT_BACK -> new MeasureLook(Particle.POOF, "burst", Sound.ENTITY_BREEZE_LAND, 0.9f);
            case REACHING -> new MeasureLook(Particle.ENCHANT, "ring", Sound.ITEM_SPYGLASS_USE, 1.2f);
            case REACH_BACK -> new MeasureLook(Particle.POOF, "trail", Sound.ITEM_SPYGLASS_STOP_USING, 1.0f);
            case SLICK -> new MeasureLook(Particle.SNOWFLAKE, "ring", Sound.BLOCK_POWDER_SNOW_STEP, 1.4f);
            case GRIP_BACK -> new MeasureLook(Particle.POOF, "trail", Sound.BLOCK_GRAVEL_STEP, 1.0f);
            case STRIDING -> new MeasureLook(Particle.CLOUD, "ring", Sound.ENTITY_HORSE_STEP, 1.3f);
            case STRIDE_BACK -> new MeasureLook(Particle.POOF, "trail", Sound.ENTITY_HORSE_LAND, 0.9f);
            case DRAWN_BACK -> new MeasureLook(Particle.ENCHANT, "halo", Sound.ITEM_SPYGLASS_USE, 0.8f);
            case VIEW_BACK -> new MeasureLook(Particle.POOF, "halo", Sound.ITEM_SPYGLASS_STOP_USING, 0.8f);
        };
    }
    private Measures.Server measured() {
        return new Measures.Server() {
            @Override public void cue(LivingEntity body, Measures.Cue cue) {
                var look = look(cue);
                Stage.this.cue(body, body instanceof Player player ? player : null, look.particle, look.shape, look.sound, look.pitch);
            }
            @Override public void spark(LivingEntity body, Measures.Kind kind) {
                var at = body.getLocation();
                puff(body instanceof Player player ? audience(player, at) : new ArrayList<>(at.getNearbyPlayers(32)), at,
                        kind == Measures.Kind.GRIP ? Particle.SNOWFLAKE : kind == Measures.Kind.STRIDE ? Particle.CLOUD : Particle.END_ROD, List.of(new Vector(0, 0.1, 0)));
            }
            @Override public boolean has(LivingEntity body, Measures.Kind kind) { return body.getAttribute(attribute(kind)) != null; }
            @Override public boolean there(LivingEntity body) { return body.isValid() && !body.isDead() && (!(body instanceof Player player) || player.isOnline()); }
            @Override public void set(LivingEntity body, Measures.Kind kind, double value) { measure(body, kind, value); }
            @Override public void unhurt(LivingEntity body, boolean on) { Stage.unhurt(body, on); }
            @Override public void anew(LivingEntity body) { body.setFallDistance(0); }
            @Override public void moved(LivingEntity body, int ticks) {
                if (body instanceof Player player) Moved.mark(player, ticks);
                for (Entity rider : body.getPassengers()) if (rider instanceof Player player) Moved.mark(player, ticks);
            }
            @Override public void spare(Player player, double fall, long ticks) { Stage.this.spare(player, fall, ticks); }
            @Override public double height(LivingEntity body) { return body.getLocation().getY(); }
            // What their own game wants counts as well as what the server took from it: a plugin that calls a crouch
            // off leaves the player's game crouching, and it is their game that holds them at an edge.
            @Override public boolean crouched(LivingEntity body) { return body instanceof Player player && (player.isSneaking() || player.getCurrentInput().isSneak()); }
        };
    }

    /**
     * One of the game's own fireworks is shown to burst there, and nothing else of it happens. The server never lets
     * it live a tick: it is made, shown to whoever may know the holder is there, told to burst in their games and
     * taken away again, all at once. So it does not fly, strikes no block, makes no sound of launching, and the
     * server's own burst, which hurts whatever is alive within five blocks, wakes sleepers and is heard by sculk,
     * never takes place. A spot inside a block goes up to three blocks higher for room. No oftener than every two
     * seconds for one holder, counted only for a burst somebody is shown: the game shows a firework to nobody further
     * from it than {@link #FLARE_SEEN} blocks, its holder included.
     */
    /** How far off, measured level, the game shows a firework to a player unless a server has set it otherwise. */
    static final double FLARE_SEEN = 64;
    public void flare(Player source, Location at, org.bukkit.FireworkEffect effect) {
        var world = at.getWorld();
        if (world == null || !source.isOnline() || !world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) return;
        var seen = audience(source, at);
        seen.removeIf(viewer -> {
            var from = viewer.getLocation();
            double x = from.getX() - at.getX(), z = from.getZ() - at.getZ();
            return x * x + z * z > FLARE_SEEN * FLARE_SEEN;
        });
        if (seen.isEmpty() || often(source, "flare", 40)) return;
        var spot = at.clone();
        for (int up = 0; up < 3 && !spot.getBlock().isPassable(); up++) spot.add(0, 1, 0);
        var burst = world.spawn(spot, org.bukkit.entity.Firework.class, made -> {
            made.setVisibleByDefault(false);
            made.setSilent(true);
            made.setPersistent(false);
            var meta = made.getFireworkMeta();
            meta.addEffect(effect);
            made.setFireworkMeta(meta);
        });
        // Something refused it a place in the world: then there is nothing to show.
        if (!burst.isValid()) return;
        for (Player viewer : seen) viewer.showEntity(plugin, burst);
        burst.playEffect(org.bukkit.EntityEffect.FIREWORK_EXPLODE);
        burst.remove();
    }

    // ------------------------------------------------------------------ being somewhere else

    /**
     * Ground a flower stands on, by name. The game's own list of dirt cannot be relied on for this: seen on a 26.2
     * server it held only dirt, coarse dirt and rooted dirt, so nothing was strewn on grass.
     */
    static final Set<org.bukkit.Material> SOIL = java.util.stream.Stream.of("GRASS_BLOCK", "DIRT", "COARSE_DIRT", "ROOTED_DIRT", "PODZOL", "MYCELIUM",
            "MOSS_BLOCK", "PALE_MOSS_BLOCK", "MUD", "MUDDY_MANGROVE_ROOTS", "FARMLAND").map(org.bukkit.Material::getMaterial).filter(java.util.Objects::nonNull)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    /** Where the holder's own feet would fit at or just above a place; null when they fit nowhere there. */
    static Location standing(Player player, Location near) {
        for (int up = 0; up <= 2; up++) {
            var spot = near.clone().add(0, up, 0);
            if (spot.getWorld().isChunkLoaded(spot.getBlockX() >> 4, spot.getBlockZ() >> 4) && spot.getY() < spot.getWorld().getMaxHeight() && !player.collidesAt(spot)) return spot;
        }
        return null;
    }
    private void blink(Location at, Player source) {
        var seen = audience(source, at);
        puff(seen, at, Particle.REVERSE_PORTAL, Motion.points("burst", 1.8, now));
        play(seen, at, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f);
    }
    /**
     * As an ender pearl would take them, so that ground closed to pearls is closed to this as well. A guard that hands
     * the pearl back when it refuses (GriefPrevention does) hands back one that was never thrown: it is taken again.
     */
    private static boolean asPearl(Player player, Location spot) {
        int before = pearls(player);
        boolean went = player.teleport(spot, PlayerTeleportEvent.TeleportCause.ENDER_PEARL);
        int handed = pearls(player) - before;
        if (!went && handed > 0) player.getInventory().removeItem(new ItemStack(org.bukkit.Material.ENDER_PEARL, handed));
        return went;
    }
    private static int pearls(Player player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getContents()) if (stack != null && stack.getType() == org.bukkit.Material.ENDER_PEARL) count += stack.getAmount();
        return count;
    }
    public boolean put(Player player, Location spot) {
        var from = player.getLocation();
        if (!player.isOnline() || player.isDead()) return false;
        Long marked = Moved.marked(player);
        Moved.mark(player, 20);
        if (!asPearl(player, spot)) { Moved.back(player, marked); return false; }
        player.setFallDistance(0);
        blink(from, player); blink(spot, player);
        return true;
    }
    public void swap(Player player, LivingEntity other) {
        if (!other.isValid() || !player.isOnline() || player.isDead() || !other.getWorld().equals(player.getWorld())) return;
        Location mine = player.getLocation(), theirs = other.getLocation();
        var spot = standing(player, theirs.clone().setDirection(mine.getDirection()));
        if (spot == null) return;
        // Asked about where the other stood; where the holder's feet fit only a block or two higher, that is asked about too.
        if (spot.getBlockY() != theirs.getBlockY() && !obtuseloot.protection.Ask.enter(player, spot)) return;
        Long marked = Moved.marked(player);
        Moved.mark(player, 20);
        if (!asPearl(player, spot)) { Moved.back(player, marked); return; }
        player.setFallDistance(0);
        if (other instanceof Player moved) Moved.mark(moved, 20);
        // Half a swap is not a swap: where the other may not be taken, the holder goes back to where they stood.
        if (!other.teleport(mine.clone().setDirection(theirs.getDirection()))) { asPearl(player, mine); return; }
        blink(mine, player); blink(spot, player);
    }

    // ------------------------------------------------------------------ looking from somewhere else

    /**
     * The game lets a player look from another place only as a spectator. So for the time of a view the holder is one:
     * their eyes follow a thing nobody sees, which glides to the place and back, and a likeness stands where they stood.
     * Whatever hurts the likeness ends the view and hurts them instead. They cannot fly off: leaving the view by any
     * means puts them back in their body.
     */
    static final double FARTHEST_VIEW = 96;
    private static final NamespacedKey VIEW = new NamespacedKey("obtuseloot", "view"), LIKENESS = new NamespacedKey("obtuseloot", "likeness"), DOT = new NamespacedKey("obtuseloot", "dot");
    /** The block each player is breaking now, from when they begin until they leave off or it breaks: a window leaves it as it is. */
    private final Map<UUID, Location> digging = new HashMap<>();
    private static final org.bukkit.block.BlockFace[] SIDES = { org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN, org.bukkit.block.BlockFace.NORTH,
            org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST };
    /** How a dot of ours looks on a locator bar: the game's own second shape, so it is not taken for a player. */
    private static final net.kyori.adventure.key.Key DOT_STYLE = net.kyori.adventure.key.Key.key("minecraft", "bowtie");
    /** On whoever left in the air, or was there when the plugin stopped, with a fall before them that was to be spared: up to how many blocks, and for how many ticks more. */
    private static final NamespacedKey SPARED = new NamespacedKey("obtuseloot", "spared_fall");
    private static final int GLIDE = 15;
    /** How many ticks behind the thing they follow the eyes glide, and how long they stay where it came to rest. */
    private static final int CHASE = 3, LINGER = 15;
    private static final class Viewing {
        final Player player; final GameMode mode; final Location home, place; final Entity eyes, likeness;
        /** What the eyes go along with; null when they look from one place. */
        final Entity led;
        final boolean mayFly, flew; final long began;
        /** Earlier than first meant when what the eyes follow comes to rest. */
        long until;
        /** The holder's tridents that wait to come back, with how strongly each is bound to them. */
        final Map<Trident, Integer> waits = new HashMap<>();
        /** Whether the holder was sneaking when it began and has not let go since: that sneak is not a wish to leave. */
        boolean crouched;
        /** How long a fall they had spared when it began: they are put back into that fall, and it is spared them still. */
        double spared;
        /** What began it, where nobody had asked for it: whoever crouches out of it counts that against the ability. Null once told. */
        obtuseloot.ecology.Unasked unasked;
        Viewing(Player player, GameMode mode, Location home, Location place, Entity led, Entity eyes, Entity likeness, boolean mayFly, boolean flew, long began, long until) {
            this.player = player; this.mode = mode; this.home = home; this.place = place; this.led = led; this.eyes = eyes; this.likeness = likeness;
            this.mayFly = mayFly; this.flew = flew; this.began = began; this.until = until;
        }
    }
    private final Map<UUID, Viewing> views = new HashMap<>();
    /** True while this class itself moves a viewer or changes what they are, so that its own listeners let that pass. */
    private boolean ours;
    public boolean viewing(Player player) { return views.containsKey(player.getUniqueId()); }
    public boolean mayView(Player player) {
        if (viewing(player) || player.isDead() || player.isInsideVehicle() || player.isSleeping() || player.getGameMode() == GameMode.SPECTATOR) return false;
        // Whoever glides by an item is not taken out of the glide they have just paid for: looking from elsewhere would end it.
        if (aloft.gliding(player)) return false;
        // A trident on its way back to the hand is let arrive first.
        for (var trident : tridents(player)) if (trident.hasNoPhysics()) return false;
        return true;
    }
    /**
     * The player's thrown tridents that would come back to them, in the world they are in. The game drops such a
     * trident where it is, as an item, the moment it wants to come back and finds its owner looking on without a body.
     * So while its owner's eyes are away it waits: it flies, strikes and lies as a trident without the enchantment
     * would, and comes back when they do. What is changed is the thrown trident alone, never the item, and the game
     * reads it from the item again whenever the trident is loaded, so a stopped server leaves nothing changed.
     */
    private static List<Trident> tridents(Player player) {
        var mine = new ArrayList<Trident>();
        for (var trident : player.getWorld().getEntitiesByClass(Trident.class))
            if (trident.isValid() && trident.getLoyaltyLevel() > 0 && player.equals(trident.getShooter())) mine.add(trident);
        return mine;
    }
    public void view(Player player, Location place, long ticks) { look(player, place, null, ticks); }
    /**
     * The same, but the eyes go along with a thing that moves: a little behind and above a shot, looking the way it
     * flies, or over a creature's shoulder, looking where it looks. When the shot lands, or the creature dies, leaves
     * or is farther from the body than a view may be, the eyes stay a moment and then come back.
     */
    public void follow(Player player, Entity led, long ticks) {
        if (led == null || !led.isValid() || !led.getWorld().equals(player.getWorld())) return;
        look(player, beside(led), led, ticks);
    }
    /** Where the eyes are while they go along with it. */
    private static Location beside(Entity led) {
        if (led instanceof LivingEntity living) {
            Location eye = living.getEyeLocation();
            Vector facing = eye.getDirection();
            return eye.clone().subtract(facing.multiply(0.8)).add(0, 0.35, 0);
        }
        Location at = led.getLocation();
        Vector way = led.getVelocity();
        if (way.lengthSquared() < 1e-4) way = new Vector(0, -1, 0);
        way = way.clone().normalize();
        return at.clone().subtract(way.clone().multiply(1.5)).add(0, 0.4, 0).setDirection(way);
    }
    /** Whether what the eyes follow has come to rest, is gone, or is too far from the body. */
    private static boolean rests(Viewing viewing) {
        Entity led = viewing.led;
        if (!led.isValid() || led.isDead() || !led.getWorld().equals(viewing.home.getWorld())) return true;
        if (landed(led)) return true;
        return led.getLocation().distanceSquared(viewing.home) > FARTHEST_VIEW * FARTHEST_VIEW;
    }
    /** Whether a shot has come down: stuck in a block, or lying on the ground. */
    private static boolean landed(Entity shot) {
        return shot instanceof org.bukkit.entity.AbstractArrow arrow && arrow.isInBlock() || shot instanceof Projectile && shot.isOnGround();
    }

    // ------------------------------------------------------------------ going along with a shot

    /** How far off a shot may be for its holder to join it: as far as a blink takes them. */
    static final double FARTHEST_HITCH = 48;
    /** Whoever guards the way is asked this often, in ticks: each asking may be an event other plugins hear. */
    private static final int ASKED_EVERY = 10;
    private static final class Hitched {
        final Player player; final Projectile shot; final long began, until;
        /** Where they got on: where they are taken back to if the ride ends where a pearl would not have been let in. */
        Location home;
        /** The last place along the way where the holder's body fits, and the last such place its guards were asked about and let them be. */
        Location free, allowed;
        /** Whether the holder was sneaking when they got on and has not let go since: that sneak is not a wish to get off. */
        boolean crouched;
        Hitched(Player player, Projectile shot, long began, long until) { this.player = player; this.shot = shot; this.began = began; this.until = until; }
    }
    private final Map<UUID, Hitched> hitched = new HashMap<>();
    /** Each shot that carried somebody, and whom: it does not strike them for as long as it flies, on it or off it. */
    private final Map<UUID, UUID> rode = new HashMap<>();
    public boolean hitched(Player player) { return hitched.containsKey(player.getUniqueId()); }
    public boolean mayHitch(Player player, Projectile shot) {
        if (hitched(player) || viewing(player) || player.isDead() || player.isInsideVehicle() || player.isSleeping() || player.isGliding()
                || player.getGameMode() == GameMode.SPECTATOR || !shot.isValid() || shot.isInsideVehicle() || !shot.getPassengers().isEmpty()
                || !shot.getWorld().equals(player.getWorld()) || landed(shot)) return false;
        double far = shot.getLocation().distanceSquared(player.getLocation());
        return far <= 16 || far <= FARTHEST_HITCH * FARTHEST_HITCH && obtuseloot.protection.Ask.enter(player, shot.getLocation());
    }
    /**
     * The holder sits on their shot and goes where it goes. They are set down when it lands, when the time is up, when
     * whoever guards the ground ahead would not have them, or when they get off as off any mount, by sneaking; and they
     * are set down where their body last fitted, never in the wall the shot stuck in. A shot that strikes a creature is
     * gone, and the game puts them down there. The shot never strikes the one who sits on it.
     */
    public void hitch(Player player, Projectile shot, long ticks) {
        if (!player.isOnline() || !mayHitch(player, shot)) return;
        // Whoever hangs in the air is let down first.
        drop(player);
        var ride = new Hitched(player, shot, now, now + ticks);
        ride.home = ride.free = ride.allowed = player.getLocation();
        // Taken for crouching until the next tick has looked: a crouch the server is just telling of is not marked yet.
        ride.crouched = true;
        // To the game the shot is still leaving the bow while its owner is upon it, and does not strike them.
        shot.setHasLeftShooter(false);
        hitched.put(player.getUniqueId(), ride);
        if (!shot.addPassenger(player)) { hitched.remove(player.getUniqueId()); return; }
        rode.put(shot.getUniqueId(), player.getUniqueId());
        Moved.mark(player, (int) Math.min(Integer.MAX_VALUE - 100, ticks) + 40);
        var seen = audience(player, ride.free);
        puff(seen, ride.free, Particle.CLOUD, Motion.points("burst", 1.0, now));
        play(seen, ride.free, Sound.ITEM_TRIDENT_RIPTIDE_1, 1.5f);
    }
    private void hitches() {
        // A shot that has come down or is gone strikes nobody any more.
        if (!rode.isEmpty() && now % 20 == 0) rode.keySet().removeIf(id -> { var shot = Bukkit.getEntity(id); return shot == null || !shot.isValid() || landed(shot); });
        for (var ride : new ArrayList<>(hitched.values())) {
            Player player = ride.player;
            if (ride.crouched && !player.isSneaking()) ride.crouched = false;
            // Off already: they got off, died or left, or the shot struck something and is gone.
            if (!player.isOnline() || player.isDead() || !ride.shot.isValid() || !ride.shot.equals(player.getVehicle())) { alight(ride, false); continue; }
            var at = ride.shot.getLocation();
            at.setYaw(player.getLocation().getYaw()); at.setPitch(player.getLocation().getPitch());
            boolean down = landed(ride.shot);
            if (!down && !player.collidesAt(at)) {
                ride.free = at;
                if ((now - ride.began) % ASKED_EVERY == 0) {
                    if (!obtuseloot.protection.Ask.enter(player, at)) { ride.free = ride.allowed; alight(ride, true); continue; }
                    ride.allowed = at;
                }
            }
            if (down || now >= ride.until || at.getY() < at.getWorld().getMinHeight()) alight(ride, true);
        }
    }
    /** The ride is over. {@code set}: they are still on the shot and are set down where their body last fitted. */
    private void alight(Hitched ride, boolean set) {
        Player player = ride.player;
        if (hitched.remove(player.getUniqueId()) == null) return;
        if (!player.isOnline()) return;
        var spot = player.getLocation();
        if (set && ride.shot.equals(player.getVehicle())) {
            spot = ride.free;
            // Ground the guards were not yet asked about is asked about now.
            if (spot != ride.allowed && !obtuseloot.protection.Ask.enter(player, spot)) spot = ride.allowed;
            player.leaveVehicle();
        }
        // A shot gets through gaps no body does, as a pearl does. So wherever the ride ended, by landing, by time or by
        // getting off, they arrive there as by a pearl; and where a pearl would not have been let in they are taken
        // back to where they got on.
        if (!player.isDead() && spot.getWorld().equals(player.getWorld()) && !asPearl(player, spot) && ride.home.getWorld().equals(player.getWorld())) player.teleport(ride.home);
        // The fall the ride brings about does not hurt, wherever it ended.
        player.setFallDistance(0);
        soft.put(player.getUniqueId(), new Landing(now, 512));
        var here = player.getLocation();
        var seen = audience(player, here);
        puff(seen, here, Particle.CLOUD, Motion.points("burst", 1.0, now));
        play(seen, here, Sound.ENTITY_ARROW_HIT, 1.2f);
    }
    /** Getting off by sneaking is the game's own. Whoever was sneaking already when they got on lets go and sneaks again to do so. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAlight(org.bukkit.event.entity.EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        var ride = hitched.get(player.getUniqueId());
        if (ride != null && event.getDismounted().equals(ride.shot) && ride.crouched && player.isSneaking() && ride.shot.isValid() && !landed(ride.shot)) event.setCancelled(true);
    }
    /** Whoever is taken elsewhere, or made a spectator, gets off all the same: that is not their crouch's doing (a review, 2026-12-29). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRiderTaken(PlayerTeleportEvent event) { unheld(event.getPlayer()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRiderChanged(PlayerGameModeChangeEvent event) { unheld(event.getPlayer()); }
    /** Their crouch keeps them on the shot no longer. (Not named {@link #letGo}: taking a player, it took over the call that lets go of one who hung in the air at a crash.) */
    private void unheld(Player player) { var ride = hitched.get(player.getUniqueId()); if (ride != null) ride.crouched = false; }
    /**
     * A boat of the plugin's that goes through a portal is made anew on the other side by the game, mark and all, and
     * its holder put into it, after everything here has heard that they are in another world and has let the first one
     * go. It is nobody's then, and goes too: they swim, or stand, where it brought them.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBoatMade(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent event) {
        if (launching || !(event.getEntity() instanceof org.bukkit.entity.Boat boat) || !boat.getPersistentDataContainer().has(SKIFF)) return;
        Bukkit.getScheduler().runTask(plugin, () -> away(boat));
    }
    /**
     * Where another plugin took the boat away while the game was moving it to another world, the game goes on with a new
     * one all the same. That one goes too, and only then does the server complain that it was gone before.
     */
    private static void away(Entity boat) {
        if (boat.isDead()) return;
        try { boat.remove(); }
        catch (IllegalStateException gone) { if (!boat.isDead()) throw gone; }
    }
    /** A boat is being put under somebody just now. */
    private boolean launching;
    /**
     * A shot does not strike the one who sits on it, nor the one who sat on it and got off: they are beside it when
     * they do, and the game would have it strike them at once (seen on a server, 2026-12-27: 3 health).
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onStruckBySeat(org.bukkit.event.entity.ProjectileHitEvent event) {
        if (!(event.getHitEntity() instanceof Player player)) return;
        if (event.getEntity().equals(player.getVehicle()) || player.getUniqueId().equals(rode.get(event.getEntity().getUniqueId()))) event.setCancelled(true);
    }
    /**
     * Nor does it hurt them in any other way. A rocket from a crossbow is a shot as well, and one that carries a star
     * bursts where it stops, with whoever rode it still upon it or just beside it.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHurtBySeat(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
        if (rode.isEmpty() || !(event.getEntity() instanceof Player player)) return;
        if (player.getUniqueId().equals(rode.get(event.getDamager().getUniqueId()))) event.setCancelled(true);
    }
    private void look(Player player, Location place, Entity led, long ticks) {
        if (!mayView(player) || !player.isOnline() || !place.getWorld().equals(player.getWorld())) return;
        // Whoever hangs in the air is let down first: what is remembered below is how they fly of themselves.
        drop(player);
        World world = player.getWorld();
        Location home = player.getLocation(), eye = player.getEyeLocation();
        GameMode mode = player.getGameMode();
        boolean mayFly = player.getAllowFlight(), flew = player.isFlying();
        var waiting = tridents(player);
        var eyes = world.spawn(eye, ItemDisplay.class, made -> { made.setPersistent(false); made.setTeleportDuration(GLIDE); });
        var likeness = likeness(player, home);
        player.getPersistentDataContainer().set(VIEW, PersistentDataType.STRING, String.format(Locale.ROOT, "%s;%s;%f;%f;%f;%f;%f",
                mode.name(), world.getUID(), home.getX(), home.getY(), home.getZ(), home.getYaw(), home.getPitch()));
        ours = true;
        try { player.setGameMode(GameMode.SPECTATOR); } finally { ours = false; }
        // Another plugin may keep players in the mode they are in. Then there is no view.
        if (player.getGameMode() != GameMode.SPECTATOR) {
            eyes.remove(); likeness.remove(); player.getPersistentDataContainer().remove(VIEW);
            return;
        }
        player.setSpectatorTarget(eyes);
        Moved.mark(player, (int) Math.min(Integer.MAX_VALUE - 100, ticks) + 2 * GLIDE + 40);
        var viewing = new Viewing(player, mode, home, place, led, eyes, likeness, mayFly, flew, now, now + ticks + 2 * GLIDE);
        // As for a ride. Read here, a view asked for with a crouch was over a tick later, by that very crouch.
        viewing.crouched = true;
        viewing.unasked = obtuseloot.ecology.Unasked.doing();
        var landing = soft.get(player.getUniqueId());
        if (landing != null) viewing.spared = landing.fall;
        views.put(player.getUniqueId(), viewing);
        for (var trident : waiting) { viewing.waits.put(trident, trident.getLoyaltyLevel()); trident.setLoyaltyLevel(0); }
        play(audience(player, home), home, Sound.BLOCK_BEACON_ACTIVATE, 1.6f);
    }
    /** Somebody who looks like the player and stands where they are put. Not saved: a stopped server leaves none behind. */
    private Mannequin likeness(Player player, Location home) {
        return home.getWorld().spawn(home, Mannequin.class, made -> {
            made.setPersistent(false);
            made.setImmovable(true);
            made.setProfile(io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
            made.getPersistentDataContainer().set(LIKENESS, PersistentDataType.STRING, player.getUniqueId().toString());
            // It wears the look of what the holder wears and nothing of its worth: a plain thing of the same kind.
            for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HAND, EquipmentSlot.OFF_HAND)) {
                var worn = player.getInventory().getItem(slot);
                if (worn != null && !worn.getType().isAir()) made.getEquipment().setItem(slot, new ItemStack(worn.getType()));
            }
        });
    }
    private void views() {
        for (var viewing : new ArrayList<>(views.values())) {
            Player player = viewing.player;
            if (!player.isOnline() || !viewing.eyes.isValid() || !viewing.likeness.isValid() || player.getSpectatorTarget() != viewing.eyes) { end(viewing, true); continue; }
            if (viewing.crouched && !player.isSneaking()) viewing.crouched = false;
            long gone = now - viewing.began, left = viewing.until - now;
            if (left <= 0 || falling(viewing)) end(viewing, true);
            else if (viewing.led != null) {
                // The eyes go along a few ticks behind, which is what makes their way smooth; then they glide home.
                if (left == GLIDE) {
                    if (viewing.eyes instanceof ItemDisplay glides) glides.setTeleportDuration(GLIDE);
                    viewing.eyes.teleport(viewing.home.clone().add(0, player.getEyeHeight(), 0));
                } else if (left > GLIDE && gone >= 2) {
                    if (gone == 2 && viewing.eyes instanceof ItemDisplay glides) glides.setTeleportDuration(CHASE);
                    if (rests(viewing)) viewing.until = Math.min(viewing.until, now + LINGER + GLIDE);
                    else viewing.eyes.teleport(beside(viewing.led));
                }
            }
            // The eyes set out a moment after the holder began to look through them, and come back in time.
            else if (gone == 2) viewing.eyes.teleport(viewing.place);
            else if (left == GLIDE) viewing.eyes.teleport(viewing.home.clone().add(0, player.getEyeHeight(), 0));
            else if (gone > GLIDE + 2 && left > GLIDE) {
                // Once there, they turn slowly from one side to the other, so that the holder sees more than one way.
                double done = (gone - GLIDE - 2) / (double) Math.max(1, viewing.until - viewing.began - 2 * GLIDE - 2);
                viewing.eyes.setRotation(viewing.place.getYaw() - 80 + (float) (160 * done), viewing.place.getPitch());
            }
        }
    }
    /** Whether a trident that waits is falling out of the world: then its owner is wanted back at once, as the server has it. */
    private static boolean falling(Viewing viewing) {
        for (var trident : viewing.waits.keySet())
            if (trident.isValid() && trident.getLocation().getY() < trident.getWorld().getMinHeight()) return true;
        return false;
    }
    private void end(Viewing viewing, boolean home) {
        if (views.remove(viewing.player.getUniqueId()) == null) return;
        Player player = viewing.player;
        boolean back = !home;
        ours = true;
        try {
            if (player.isOnline()) {
                Moved.mark(player, 40);
                if (player.getGameMode() == GameMode.SPECTATOR) player.setSpectatorTarget(null);
                if (home) back = player.teleport(viewing.home);
                if (player.getGameMode() == GameMode.SPECTATOR) player.setGameMode(viewing.mode);
                if (viewing.mayFly) { player.setAllowFlight(true); if (viewing.flew) player.setFlying(true); }
                player.setFallDistance(0);
                // Should something have kept them from going back, at least the way down does not hurt.
                if (!back) soft.put(player.getUniqueId(), new Landing(now, 512));
                // Back in the air they were in: a fall that was spared them then is spared them now, however long they looked.
                else if (home && viewing.spared > 0) spare(player, viewing.spared);
            }
        } finally { ours = false; }
        // What is written on the player stays until they are back where they were, and is made good when they are next seen.
        if (back || !home) player.getPersistentDataContainer().remove(VIEW);
        viewing.eyes.remove(); viewing.likeness.remove();
        // From here on what happens to them happens in the game, the blow that fetched them back first of all. Whoever
        // died out there did not come back: their death is told on its own, and takes all the health they had.
        var main = obtuseloot.ObtuseLoot.get();
        if (main != null && main.getLocalEcosystem() != null && player.isOnline() && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR) main.getLocalEcosystem().back(player.getUniqueId());
        // Their tridents may come back now.
        viewing.waits.forEach((trident, bound) -> { if (trident.isValid()) trident.setLoyaltyLevel(bound); });
        if (player.isOnline()) play(audience(player, viewing.home), viewing.home, Sound.BLOCK_BEACON_DEACTIVATE, 1.6f);
    }
    /** After a stop nothing here saw coming: back to where they stood, as what they were. */
    private void seenAgain(Player player) {
        letGo(player);
        // Back in the fall they left: it is spared as it was to be, once, for the time it had left. How far they fell so far the game kept.
        var marks = player.getPersistentDataContainer();
        String owed = marks.has(SPARED, PersistentDataType.STRING) ? marks.get(SPARED, PersistentDataType.STRING) : null;
        marks.remove(SPARED);
        if (owed != null && !player.isDead()) {
            try {
                String[] parts = owed.split(";");
                double fall = Double.parseDouble(parts[0]);
                long ticks = Long.parseLong(parts[1]);
                if (fall > 0 && ticks > 0) spare(player, Math.min(Aloft.ANY, fall), Math.min(Aloft.Server.SPARED_FOR, ticks));
            } catch (RuntimeException unreadable) {
                // Written by nothing of ours: nothing is spared.
            }
        }
        var size = player.getAttribute(Attribute.SCALE);
        if (size != null && !bodies.containsKey(player.getUniqueId())) size.removeModifier(SIZE);
        // Nothing of a changed weight or reach is saved with a player; this is for whatever a reload left on them.
        for (var kind : Measures.Kind.values()) if (!measures.changed(player, kind) && measures.kept(player, kind) == kind.own) measure(player, kind, kind.own);
        if (!measures.changed(player, Measures.Kind.WEIGHT)) unhurt(player, false);
        String saved = player.getPersistentDataContainer().get(VIEW, PersistentDataType.STRING);
        if (saved == null || viewing(player)) return;
        player.getPersistentDataContainer().remove(VIEW);
        try {
            String[] parts = saved.split(";");
            World world = Bukkit.getWorld(UUID.fromString(parts[1]));
            ours = true;
            Moved.mark(player, 20);
            if (world != null) player.teleport(new Location(world, Double.parseDouble(parts[2]), Double.parseDouble(parts[3]), Double.parseDouble(parts[4]),
                    Float.parseFloat(parts[5]), Float.parseFloat(parts[6])));
            if (player.getGameMode() == GameMode.SPECTATOR) player.setGameMode(GameMode.valueOf(parts[0]));
        } catch (RuntimeException unreadable) {
            plugin.getLogger().warning("Could not put " + player.getName() + " back after an interrupted view: " + unreadable);
        } finally { ours = false; }
    }
    /**
     * Whether whatever the game would tell its listeners of came from somebody who is hushed: the player themselves,
     * a shot of theirs, or what they ride.
     */
    private boolean unheard(Entity source) {
        if (source == null || !bonds.hush()) return false;
        if (source instanceof Player player) return bonds.hushed(player.getUniqueId());
        if (source instanceof org.bukkit.entity.Projectile shot && shot.getShooter() instanceof Player shooter) return bonds.hushed(shooter.getUniqueId());
        // What they let fall is theirs, as the game itself has it when sculk asks who made a noise; so is what fell out of a block they broke.
        if (source instanceof org.bukkit.entity.Item item) return item.getThrower() != null && bonds.hushed(item.getThrower()) || quiet.contains(item);
        for (Entity rider : source.getPassengers()) if (rider instanceof Player player && bonds.hushed(player.getUniqueId())) return true;
        return false;
    }
    /** What fell out of blocks that hushed players broke. Kept only as long as the game keeps the items themselves. */
    private final Set<org.bukkit.entity.Item> quiet = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onQuietDrops(org.bukkit.event.block.BlockDropItemEvent event) {
        if (bonds.hush() && bonds.hushed(event.getPlayer().getUniqueId())) quiet.addAll(event.getItems());
    }
    private static boolean sculk(org.bukkit.Material block) {
        return block == org.bukkit.Material.SCULK_SENSOR || block == org.bukkit.Material.CALIBRATED_SCULK_SENSOR || block == org.bukkit.Material.SCULK_SHRIEKER;
    }
    /**
     * What a hushed player does is not heard by sculk or by a warden. The game asks this for each thing that would
     * hear, after it has decided that it could: so everything else about what they do happens as always, other
     * plugins are told of it as always, and what listens for other reasons (an allay for a note block, sculk that
     * feeds on a death) still does. A warden hears from its head, which is where the game says the hearing is.
     */
    @EventHandler(ignoreCancelled = true)
    public void onHeard(org.bukkit.event.block.BlockReceiveGameEvent event) {
        if (!unheard(event.getEntity())) return;
        var by = event.getBlock();
        // A warden hears from where its eyes were at the size it was made, above its feet, whatever size it has been
        // given since: so a small one stands wholly below the block it hears from, and is looked for down to its feet.
        if (sculk(by.getType()) || !by.getWorld().getNearbyEntities(new org.bukkit.util.BoundingBox(by.getX(), by.getY() - 3, by.getZ(), by.getX() + 1, by.getY() + 1, by.getZ() + 1),
                near -> near instanceof org.bukkit.entity.Warden).isEmpty())
            event.setCancelled(true);
    }
    /**
     * A creature that takes a player for its mark while it strides does not stride any more: nothing that is after a
     * player is helped over a wall, also when it was after nobody when it was given the step (a wolf struck with it).
     */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onHunted(org.bukkit.event.entity.EntityTargetLivingEntityEvent event) {
        if (MoreVerbs.Stride.turned(event.getReason(), event.getTarget()) && event.getEntity() instanceof LivingEntity body) measures.end(body, Measures.Kind.STRIDE);
    }
    /** Sculk that feels a step on itself is told by another way than what it hears; a hushed step is not felt either. */
    @EventHandler
    public void onTrodden(org.bukkit.event.player.PlayerInteractEvent event) {
        if (event.getAction() != org.bukkit.event.block.Action.PHYSICAL || event.getClickedBlock() == null) return;
        if (sculk(event.getClickedBlock().getType()) && bonds.hushed(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }
    /** Nor is the step of what a hushed player rides, or the fall of what they dropped: of those the game asks as of a creature. */
    @EventHandler(ignoreCancelled = true)
    public void onTroddenBy(org.bukkit.event.entity.EntityInteractEvent event) {
        if (sculk(event.getBlock().getType()) && unheard(event.getEntity())) event.setCancelled(true);
    }
    @EventHandler public void onJoin(PlayerJoinEvent event) { seenAgain(event.getPlayer()); }
    @EventHandler(priority = EventPriority.LOWEST) public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        var viewing = views.get(player.getUniqueId());
        if (viewing != null) end(viewing, true);
        // A shot is not saved with whoever sits on it: they get off before they go.
        var ride = hitched.get(player.getUniqueId());
        if (ride != null) alight(ride, true);
        var hold = holds.remove(player.getUniqueId());
        if (hold != null) release(hold);
        var body = bodies.remove(player.getUniqueId());
        if (body != null) scale(player, 1);
        auras.remove(player.getUniqueId()); kept.remove(player.getUniqueId()); trails.remove(player.getUniqueId());
        // Their own weight again, and what a lighter one still spared them is a spared fall like the others.
        measures.left(player);
        // After everything above has let go of them: how long a fall of theirs was to be spared, by whatever threw, rode or let them go.
        var landing = soft.remove(player.getUniqueId());
        Aloft.Spared spared = landing == null ? null : landing.left(now);
        dives.remove(player.getUniqueId());
        var notice = notices.remove(player.getUniqueId());
        if (notice != null) notice.bar.removeAll();
        // Before the game saves them: a rider who leaves would take the mount along, and a carried creature would be dropped unseen.
        bonds.gone(player);
        images.gone(player);
        digging.remove(player.getUniqueId());
        aloft.left(player, spared);
        borders.remove(player.getUniqueId());
    }
    /** Where the game itself would have each player wake, as it stood before any plugin was heard. */
    private final Map<UUID, Location> proposed = new HashMap<>();
    @EventHandler(priority = EventPriority.LOWEST)
    public void onWaking(org.bukkit.event.player.PlayerRespawnEvent event) {
        proposed.put(event.getPlayer().getUniqueId(), event.getRespawnLocation().clone());
    }
    /**
     * Whoever made camp and died wakes there, in place of the game's own place and of no other. A plugin that has
     * its own place for the dead (an arena, a jail, a spawn) is obeyed whenever it speaks: one that spoke before
     * this has changed the game's place, and the camp is not put over it; one that speaks after has the last word.
     * Either way the camp is not used up. Whoever dies in adventure mode wakes where the game says: there the
     * server, and not its players, decides what is set down where. Leaving the End is no death; a respawn that a
     * plugin carries out for somebody dead is one. An event that a plugin makes up for somebody alive, to learn
     * where they would wake, is none, and uses no camp up.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onWake(org.bukkit.event.player.PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Location games = proposed.remove(player.getUniqueId());
        if (event.getRespawnReason() == org.bukkit.event.player.PlayerRespawnEvent.RespawnReason.END_PORTAL) return;
        if (games == null || !player.isDead() || !games.equals(event.getRespawnLocation()) || player.getGameMode() == GameMode.ADVENTURE) return;
        Location camp = bonds.waking(player);
        if (camp == null) return;
        event.setRespawnLocation(camp);
        waking.put(player.getUniqueId(), camp);
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWoken(org.bukkit.event.player.PlayerRespawnEvent event) {
        Location camp = waking.remove(event.getPlayer().getUniqueId());
        if (camp == null) return;
        Location at = event.getRespawnLocation();
        if (at.isWorldLoaded() && at.getWorld().equals(camp.getWorld()) && at.distanceSquared(camp) < 0.01) bonds.woke(event.getPlayer());
    }
    /** The camp each player was sent to wake at, between the two listeners of one respawn. */
    private final Map<UUID, Location> waking = new HashMap<>();
    /** Whether a young creature is kept young, by the game's own word for it; null for one that is not young or cannot be kept. */
    private static Boolean kept(LivingEntity body) {
        if (body instanceof org.bukkit.entity.Tadpole tadpole) return tadpole.getAgeLock();
        if (body instanceof org.bukkit.entity.Ageable young && !young.isAdult()) return young.getAgeLock();
        return null;
    }
    /** For how many ticks the game takes no second use of its golden dandelion on a creature, and when each was last kept young or let grow. */
    private static final int AGE_SET = 40;
    /** How long an animal that was fed is in the mood, in ticks, as the game sets it. */
    private static final int IN_LOVE = 600;
    /** Animals the game never breeds, whatever they are fed. */
    private static final java.util.Set<String> CHILDLESS = java.util.Set.of("mule", "skeleton_horse", "zombie_horse", "camel_husk", "zombie_nautilus", "happy_ghast", "parrot", "polar_bear");
    /** On an armor stand: its arms were given it by a pose. */
    private static final NamespacedKey LENT_ARMS = new NamespacedKey("obtuseloot", "lent_arms");
    /** On an armor stand: how it stood before it struck a pose, and the pose, eighteen angles each. */
    private static final NamespacedKey STANCE = new NamespacedKey("obtuseloot", "stance");
    /** On a boat: it is the plugin's, and is gone when its holder is out of it. */
    private static final NamespacedKey SKIFF = new NamespacedKey("obtuseloot", "skiff");
    private final Map<UUID, Long> ageSet = new HashMap<>();
    /** Every keeping-young and letting-grow that took place, the game's own and this plugin's, which announces its own the same way. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAgeLock(io.papermc.paper.event.player.PlayerToggleEntityAgeLockEvent event) {
        ageSet.values().removeIf(at -> now - at >= AGE_SET);
        ageSet.put(event.getEntity().getUniqueId(), now);
    }
    @EventHandler public void onDeath(PlayerDeathEvent event) {
        var viewing = views.get(event.getEntity().getUniqueId());
        if (viewing != null) end(viewing, false);
        drop(event.getEntity());
        bonds.ended(event.getEntity());
        aloft.gone(event.getEntity());
        images.ended(event.getEntity());
    }
    /**
     * What ends only with a death that takes place. Another plugin may call a death off, as an arena does, and whoever
     * lives on keeps the weight, the reach and the reddened sight they had: nobody would begin them again.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDied(PlayerDeathEvent event) {
        bonds.died(event.getEntity());
        bonds.sightEnded(event.getEntity());
        measures.ended(event.getEntity());
    }
    /** Whatever really hurts a player who carries a creature has them set it down. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0) bonds.hurt(player);
    }
    /**
     * Leaving the eyes, as a spectator can by sneaking, ends the view; it never leaves the holder free to fly about.
     * Whoever was sneaking already when the view began did not ask to leave it: they let go and sneak again to do so.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onLeaveEyes(com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent event) {
        var viewing = views.get(event.getPlayer().getUniqueId());
        if (viewing == null || ours) return;
        event.setCancelled(true);
        if (viewing.crouched && event.getPlayer().isSneaking()) return;
        // Out of one that nobody asked for, of their own will, and while it was still away from them: that counts against it.
        if (viewing.unasked != null && event.getPlayer().isSneaking() && viewing.until - now > GLIDE) {
            var ecosystem = obtuseloot.ObtuseLoot.get() == null ? null : obtuseloot.ObtuseLoot.get().getLocalEcosystem();
            if (ecosystem != null) ecosystem.refused(viewing.unasked);
            viewing.unasked = null;
        }
        Bukkit.getScheduler().runTask(plugin, () -> end(viewing, true));
    }
    /** A spectator's own way of going to another player is closed. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onViewerLeaves(PlayerTeleportEvent event) {
        if (!ours && event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && views.containsKey(event.getPlayer().getUniqueId())) event.setCancelled(true);
    }
    /**
     * Wherever something else sends them, they go as themselves. Only when they are sent: a teleport that another plugin
     * refuses moves nobody, and the view goes on.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onViewerMoved(PlayerTeleportEvent event) {
        var viewing = views.get(event.getPlayer().getUniqueId());
        if (viewing != null && !ours) Bukkit.getScheduler().runTask(plugin, () -> end(viewing, false));
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onViewerChanged(PlayerGameModeChangeEvent event) {
        var viewing = views.get(event.getPlayer().getUniqueId());
        if (viewing != null && !ours) Bukkit.getScheduler().runTask(plugin, () -> end(viewing, true));
        // The new mode decides anew who may fly. Let go before it does, so that what is given back is not laid over it.
        drop(event.getPlayer());
    }
    /** Should a likeness die all the same (the void, a command, another plugin), it leaves nothing: what it wore was never anybody's. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLikenessDied(org.bukkit.event.entity.EntityDeathEvent event) {
        if (!event.getEntity().getPersistentDataContainer().has(LIKENESS, PersistentDataType.STRING)) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onLikenessHurt(EntityDamageEvent event) {
        String whose = event.getEntity().getPersistentDataContainer().get(LIKENESS, PersistentDataType.STRING);
        if (whose == null) return;
        event.setCancelled(true);
        // One that was left to be hunted is struck in vain until its time is up.
        if (bonds.lure(event.getEntity())) return;
        var viewing = views.get(UUID.fromString(whose));
        if (viewing == null) { event.getEntity().remove(); return; }
        double damage = event.getDamage();
        Entity by = event instanceof EntityDamageByEntityEvent hit ? hit.getDamager() : null;
        end(viewing, true);
        // What struck the likeness strikes the one who is back in their body.
        if (by != null) viewing.player.damage(damage, by); else viewing.player.damage(damage);
    }

    // ------------------------------------------------------------------ a shot at its highest

    private static final class Shot {
        final Projectile shot; final Player shooter; double rising; int age;
        Shot(Projectile shot, Player shooter) { this.shot = shot; this.shooter = shooter; this.rising = shot.getVelocity().getY(); }
    }
    private final Map<UUID, Shot> shots = new HashMap<>();
    private BiConsumer<Player, Projectile> highest = (shooter, shot) -> { };
    /** Told once for each watched shot that was going up, in the tick in which it stops doing so. */
    public void onHighest(BiConsumer<Player, Projectile> told) { highest = told; }
    public void watch(Player shooter, Projectile shot) { shots.put(shot.getUniqueId(), new Shot(shot, shooter)); }
    private void shots() {
        if (shots.isEmpty()) return;
        var reached = new ArrayList<Shot>();
        for (var each = shots.values().iterator(); each.hasNext();) {
            var watched = each.next();
            var shot = watched.shot;
            if (!shot.isValid() || !watched.shooter.isOnline() || shot.isOnGround() || shot instanceof org.bukkit.entity.AbstractArrow arrow && arrow.isInBlock() || ++watched.age > 600) { each.remove(); continue; }
            double rising = shot.getVelocity().getY();
            if (watched.rising > 0 && rising <= 0) { each.remove(); reached.add(watched); } else watched.rising = Math.max(watched.rising, rising);
        }
        for (var watched : reached) highest.accept(watched.shooter, watched.shot);
    }

    // ------------------------------------------------------------------ what joins two things for a while

    private record Look(Particle particle, String shape, Sound sound, float pitch) { }
    /** How each beginning and each end looks and sounds. A null sound is one that only shows. */
    private static Look look(Bonds.Cue cue) {
        return switch (cue) {
            case LIFTED -> new Look(Particle.CLOUD, "ring", Sound.ENTITY_HORSE_SADDLE, 1.3f);
            case SET_DOWN -> new Look(Particle.POOF, "burst", Sound.BLOCK_WOOL_FALL, 0.9f);
            case MOUNTED -> new Look(Particle.CLOUD, "ring", Sound.ENTITY_PIG_SADDLE, 1.0f);
            case DISMOUNTED -> new Look(Particle.POOF, "burst", Sound.ENTITY_HORSE_SADDLE, 0.7f);
            case TIED -> new Look(Particle.CRIT, "ring", Sound.ITEM_LEAD_TIED, 1.0f);
            case LOOSED -> new Look(Particle.POOF, "burst", Sound.ITEM_LEAD_BREAK, 1.0f);
            case LURE -> new Look(Particle.POOF, "column", Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.2f);
            case LURE_GONE -> new Look(Particle.POOF, "burst", Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.4f);
            case RECALLED -> new Look(Particle.REVERSE_PORTAL, "trail", null, 1);
            case GUIDED -> new Look(Particle.END_ROD, "burst", Sound.ENTITY_PHANTOM_FLAP, 1.5f);
            case GUIDE_OVER -> new Look(Particle.POOF, "trail", Sound.ENTITY_PHANTOM_FLAP, 0.8f);
            case GATHER -> new Look(Particle.PORTAL, "spiral", Sound.BLOCK_CONDUIT_ACTIVATE, 1.4f);
            case GATHERING -> new Look(Particle.PORTAL, "ring", null, 1);
            case GATHER_OVER -> new Look(Particle.POOF, "burst", Sound.BLOCK_CONDUIT_DEACTIVATE, 1.4f);
            case LIT -> new Look(Particle.SMALL_FLAME, "halo", Sound.ITEM_FLINTANDSTEEL_USE, 1.2f);
            case DARK -> new Look(Particle.SMOKE, "halo", Sound.BLOCK_CANDLE_EXTINGUISH, 1.0f);
            case BLOOM -> new Look(Particle.HAPPY_VILLAGER, "ring", Sound.BLOCK_MOSS_PLACE, 1.3f);
            case WILT -> new Look(Particle.COMPOSTER, "trail", Sound.BLOCK_GRASS_BREAK, 1.3f);
            case SKY -> new Look(Particle.END_ROD, "halo", Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f);
            case SKY_OVER -> new Look(Particle.END_ROD, "halo", Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f);
            case TINT -> new Look(Particle.CRIMSON_SPORE, "halo", Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f);
            case TINT_OVER -> new Look(Particle.CRIMSON_SPORE, "halo", null, 1);
            case MARKED -> new Look(Particle.END_ROD, "halo", Sound.BLOCK_NOTE_BLOCK_CHIME, 1.6f);
            case MARK_OVER -> new Look(Particle.POOF, "halo", Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f);
            case WINDOW -> new Look(Particle.END_ROD, "ring", Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.4f);
            case WINDOW_OVER -> new Look(Particle.POOF, "ring", Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f);
            case HUSHED -> new Look(Particle.WHITE_ASH, "column", Sound.BLOCK_WOOL_PLACE, 0.6f);
            case HUSH_OVER -> new Look(Particle.POOF, "trail", Sound.BLOCK_WOOL_BREAK, 0.8f);
            case BENCH -> new Look(Particle.WAX_ON, "ring", Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, 1.2f);
            case GAUGED -> new Look(Particle.SCRAPE, "halo", Sound.BLOCK_NOTE_BLOCK_HAT, 1.4f);
            case DOUSED -> new Look(Particle.CLOUD, "ring", Sound.BLOCK_FIRE_EXTINGUISH, 1.0f);
            case SOAKED -> new Look(Particle.FALLING_WATER, "ring", Sound.WEATHER_RAIN, 1.4f);
            case DYED -> new Look(Particle.WAX_OFF, "halo", Sound.ITEM_DYE_USE, 1.0f);
            case CAMPED -> new Look(Particle.CAMPFIRE_COSY_SMOKE, "column", Sound.BLOCK_CAMPFIRE_CRACKLE, 1.0f);
            case CAMP_OVER -> new Look(Particle.SMOKE, "column", Sound.BLOCK_CAMPFIRE_CRACKLE, 0.6f);
            case WOKE -> new Look(Particle.END_ROD, "ring", Sound.BLOCK_CAMPFIRE_CRACKLE, 1.4f);
            // The bells sound for themselves; whoever was the cause has notes about them.
            case PEALED -> new Look(Particle.NOTE, "halo", Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f);
            case RESTED -> new Look(Particle.WHITE_ASH, "column", Sound.BLOCK_WOOL_FALL, 0.6f);
            case SEATED -> new Look(Particle.POOF, "ring", Sound.BLOCK_WOOL_PLACE, 0.9f);
            case ROSE -> new Look(Particle.POOF, "ring", Sound.BLOCK_WOOL_BREAK, 1.1f);
            // The game's own sounds for its golden dandelion, which this does the work of.
            case KEPT_YOUNG -> new Look(Particle.WAX_ON, "halo", Sound.ITEM_GOLDEN_DANDELION_USE, 1.0f);
            case GROWS_ON -> new Look(Particle.HAPPY_VILLAGER, "column", Sound.ITEM_GOLDEN_DANDELION_UNUSE, 1.0f);
            case STASHED -> new Look(Particle.PORTAL, "ring", Sound.BLOCK_ENDER_CHEST_OPEN, 1.0f);
            case TRAIL -> new Look(Particle.END_ROD, "ring", Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f);
            case TRAIL_OVER -> new Look(Particle.END_ROD, "ring", Sound.BLOCK_AMETHYST_BLOCK_BREAK, 0.8f);
            // The hearts are the game's own, as is the sound of the feeding this stands for.
            case COURTED -> new Look(Particle.CHERRY_LEAVES, "halo", Sound.ENTITY_GENERIC_EAT, 1.2f);
            case LAUNCHED -> new Look(Particle.SPLASH, "ring", Sound.ENTITY_BOAT_PADDLE_WATER, 1.0f);
            case SUNK -> new Look(Particle.BUBBLE_POP, "ring", Sound.ENTITY_PLAYER_SPLASH, 1.4f);
            case POSED -> new Look(Particle.WAX_ON, "ring", Sound.ENTITY_ARMOR_STAND_PLACE, 1.4f);
            case AT_EASE -> new Look(Particle.WAX_OFF, "ring", Sound.ENTITY_ARMOR_STAND_PLACE, 0.9f);
        };
    }
    /** The border each player is shown in place of the world's while the edges of their sight are red. */
    private final Map<UUID, org.bukkit.WorldBorder> borders = new HashMap<>();
    /** Each world's own border as it was a tick ago, and since when it has stood as it stands. */
    private record BorderSeen(double size, double x, double z, long since) { }
    private final Map<UUID, BorderSeen> borderSeen = new HashMap<>();
    /** A world's border that moved is taken to stand still again after this many ticks without moving. */
    static final int BORDER_STILL = 40;
    /**
     * Looked at every tick, so that it is known before anything is begun or paid for whether a world's border is on
     * the move. The server's interface has no question for that. A border first seen is taken to stand.
     */
    private void borders() {
        var worlds = Bukkit.getWorlds();
        for (World world : worlds) {
            var border = world.getWorldBorder();
            var center = border.getCenter();
            var seen = borderSeen.get(world.getUID());
            if (seen == null || seen.size != border.getSize() || seen.x != center.getX() || seen.z != center.getZ())
                borderSeen.put(world.getUID(), new BorderSeen(border.getSize(), center.getX(), center.getZ(), seen == null ? now - BORDER_STILL : now));
        }
        if (borderSeen.size() > worlds.size()) borderSeen.keySet().removeIf(id -> Bukkit.getWorld(id) == null);
    }
    /**
     * From how many blocks off a border must warn so that somebody {@code edge} blocks from it sees that much red: the
     * game shows one less the share of the warning distance they still have to go. Never nearer than the world's own
     * warning, and in steps of about a hundredth, so that walking does not send a new one every few paces.
     */
    static int warning(double edge, double depth, int own) {
        double wanted = Math.min(Integer.MAX_VALUE, Math.ceil(edge / (1 - Math.min(0.99, Math.max(0, depth)))));
        long step = Math.max(1, Long.highestOneBit((long) wanted) >> 7);
        long stepped = (long) Math.ceil(wanted / step) * step;
        return (int) Math.min(Integer.MAX_VALUE, Math.max(own, stepped));
    }
    /** Whether an ability on something the player has on does that act: its name as an ability is written, with what stands before and after it. */
    private boolean has(Player player, String act) {
        var equipment = plugin instanceof obtuseloot.ObtuseLoot own ? own.getEquipmentAbilities() : null;
        var worn = equipment == null ? null : equipment.equipped(player.getUniqueId());
        if (worn == null) return false;
        for (var binding : worn.values()) {
            var abilities = binding.artifact().getAbilities();
            if (abilities == null) continue;
            for (var entry : abilities.entries()) if (entry.effectPattern() != null && entry.effectPattern().contains(act)) return true;
        }
        return false;
    }
    /** No line is drawn with more particles than this. */
    private static final int LINE = 48;
    private Bonds.Server server() {
        return new Bonds.Server() {
            @Override public void cue(Player source, Location at, Bonds.Cue cue, double tall) {
                var look = look(cue);
                var seen = audience(source, at);
                puff(seen, at, look.particle, Motion.points(look.shape, tall, now));
                if (look.sound != null) play(seen, at, look.sound, look.pitch);
            }
            @Override public void line(Player source, Location from, Location to, Bonds.Cue as) {
                if (!from.getWorld().equals(to.getWorld())) return;
                var along = to.toVector().subtract(from.toVector());
                int steps = (int) Math.clamp(Math.round(along.length() * 2), 1, LINE);
                var points = new ArrayList<Vector>();
                for (int step = 0; step <= steps; step++) points.add(along.clone().multiply(step / (double) steps));
                puff(audience(source, from), from, look(as).particle, points);
            }
            @Override public void spark(Player source, Location at) { puff(audience(source, at), at, Particle.END_ROD, List.of(new Vector())); }
            @Override public java.util.Collection<Player> near(Player source, Location at) { return audience(source, at); }
            @Override public java.util.Collection<? extends Player> players() { return Bukkit.getOnlinePlayers(); }
            @Override public boolean remembers(Player player) { return has(player, ".do-recall-"); }
            @Override public LivingEntity likeness(Player of, Location at) { return loaded(at) ? Stage.this.likeness(of, at) : null; }
            @Override public boolean put(Player player, Location spot) { return Stage.this.put(player, spot); }
            private static boolean loaded(Location at) { return at.getWorld() != null && at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4); }
            @Override public boolean air(Location at) { return loaded(at) && at.getBlock().getType().isAir(); }
            @Override public boolean soil(Location at) {
                if (!loaded(at)) return false;
                var block = at.getBlock();
                var below = block.getRelative(org.bukkit.block.BlockFace.DOWN).getType();
                return block.getType().isAir() && (SOIL.contains(below) || org.bukkit.Tag.DIRT.isTagged(below));
            }
            @Override public boolean open(Location at) { return loaded(at) && at.getBlock().isPassable() && at.clone().add(0, 1, 0).getBlock().isPassable(); }
            @Override public void light(Player viewer, Location at, int level) {
                var light = (org.bukkit.block.data.type.Light) org.bukkit.Material.LIGHT.createBlockData();
                light.setLevel(Math.clamp(level, 1, light.getMaximumLevel()));
                viewer.sendBlockChange(at, light);
            }
            @Override public void plant(Player viewer, Location at, String what) {
                var plant = org.bukkit.Material.matchMaterial(what);
                if (plant != null && plant.isBlock()) viewer.sendBlockChange(at, plant.createBlockData());
            }
            @Override public void real(Player viewer, Location at) { if (loaded(at)) viewer.sendBlockChange(at, at.getBlock().getBlockData()); }
            @Override public long hour(Player player) { return player.getWorld().getTime(); }
            @Override public void sky(Player viewer, Long hour) {
                if (hour == null) viewer.resetPlayerTime(); else viewer.setPlayerTime(hour, false);
            }
            @Override public boolean skyTaken(Player player) { return !player.isPlayerTimeRelative() || player.getPlayerTimeOffset() != 0; }
            @Override public void tint(Player viewer, Double depth) {
                UUID id = viewer.getUniqueId();
                if (depth == null) {
                    var mine = borders.remove(id);
                    if (mine != null && viewer.isOnline() && viewer.getWorldBorder() == mine) viewer.setWorldBorder(null);
                    return;
                }
                // A border of their own that lies exactly where the world's does: only how near it warns is ours.
                var real = viewer.getWorld().getWorldBorder();
                var center = real.getCenter();
                var mine = borders.computeIfAbsent(id, first -> Bukkit.createWorldBorder());
                if (mine.getCenter().getX() != center.getX() || mine.getCenter().getZ() != center.getZ()) mine.setCenter(center.getX(), center.getZ());
                if (mine.getSize() != real.getSize()) mine.setSize(real.getSize());
                if (mine.getWarningTimeTicks() != real.getWarningTimeTicks()) mine.setWarningTimeTicks(real.getWarningTimeTicks());
                var at = viewer.getLocation();
                double edge = Math.max(0, real.getSize() / 2 - Math.max(Math.abs(at.getX() - center.getX()), Math.abs(at.getZ() - center.getZ())));
                int warns = warning(edge, depth, real.getWarningDistance());
                if (mine.getWarningDistance() != warns) mine.setWarningDistance(warns);
                if (viewer.getWorldBorder() != mine) viewer.setWorldBorder(mine);
            }
            @Override public boolean bar(Player player) {
                var reach = player.getAttribute(Attribute.WAYPOINT_RECEIVE_RANGE);
                return !Boolean.FALSE.equals(player.getWorld().getGameRuleValue(org.bukkit.GameRules.LOCATOR_BAR)) && reach != null && reach.getValue() > 0;
            }
            @Override public LivingEntity dot(Player viewer, Location at, String color) {
                if (!loaded(at)) return null;
                var dye = org.bukkit.DyeColor.valueOf(color.toUpperCase(java.util.Locale.ROOT)).getColor();
                var dot = at.getWorld().spawn(at, org.bukkit.entity.ArmorStand.class, made -> {
                    made.setVisibleByDefault(false);
                    made.setPersistent(false);
                    made.setInvisible(true); made.setMarker(true); made.setGravity(false); made.setSilent(true); made.setInvulnerable(true); made.setCollidable(false);
                    // Whoever looks on as a ghost sees the unseen faintly: then let it be a speck with nothing to it.
                    made.setSmall(true); made.setBasePlate(false);
                    var size = made.getAttribute(Attribute.SCALE);
                    if (size != null) size.setBaseValue(0.0625);
                    // Nothing can be put on it, by a hand or by a dispenser: it would be gone with it.
                    made.addDisabledSlots(org.bukkit.inventory.EquipmentSlot.values());
                    // Where a server lets its armor stands stand still, this one would never live a tick, and the game joins nothing to a bar before that.
                    made.setCanTick(true);
                    made.setWaypointColor(dye);
                    made.setWaypointStyle(DOT_STYLE);
                    made.getPersistentDataContainer().set(DOT, PersistentDataType.STRING, viewer.getUniqueId().toString());
                });
                // Something refused it a place in the world: then there is nothing to show.
                if (!dot.isValid()) { dot.remove(); return null; }
                viewer.showEntity(plugin, dot);
                return dot;
            }
            @Override public void shine(LivingEntity dot, double far) {
                var range = dot.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE);
                if (range != null) range.setBaseValue(far);
            }
            @Override public boolean move(LivingEntity dot, Location to) { return loaded(to) && dot.teleport(to); }
            @Override public void undot(LivingEntity dot) { dot.remove(); }
            @Override public boolean slain(Entity thing) {
                if (thing instanceof Player player) return !player.isOnline() || player.isDead();
                // Out of the world with life in it: put away with its ground, or gone as creatures go when nobody is near. Not dead.
                return thing instanceof LivingEntity living ? living.getHealth() <= 0 : thing.isDead();
            }
            @Override public Entity again(Entity thing) { var now = Bukkit.getEntity(thing.getUniqueId()); return now != null && now.isValid() ? now : null; }
            @Override public boolean lively(Location at) {
                return loaded(at) && at.getWorld().getChunkAt(at.getBlockX() >> 4, at.getBlockZ() >> 4, false).getLoadLevel() == org.bukkit.Chunk.LoadLevel.ENTITY_TICKING;
            }
            @Override public boolean hidden(Player viewer, Entity thing) {
                if (!viewer.canSee(thing) || thing instanceof LivingEntity living && living.isInvisible()) return true;
                if (!(thing instanceof Player other)) return false;
                // The game's own rule for its bars: whoever crouches, is unseen or wears a head has no reach to show by, and nobody shows from farther than theirs.
                var reach = other.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE);
                return !other.isOnline() || other.getGameMode() == GameMode.SPECTATOR || reach == null || !other.getWorld().equals(viewer.getWorld())
                        || other.getLocation().distance(viewer.getLocation()) >= reach.getValue();
            }
            @Override public boolean wall(Location at) {
                if (!loaded(at)) return false;
                var block = at.getBlock();
                var type = block.getType();
                // What is shown in its place is walked on as itself by the server and as the unseen block by a game that believes in it: so only where the two walk alike.
                if (!type.isOccluding() || type.getSlipperiness() != org.bukkit.Material.BARRIER.getSlipperiness() || block.getState(false) instanceof org.bukkit.block.TileState) return false;
                var boxes = block.getCollisionShape().getBoundingBoxes();
                if (boxes.size() != 1) return false;
                var box = boxes.iterator().next();
                if (box.getMinX() != 0 || box.getMinY() != 0 || box.getMinZ() != 0 || box.getMaxX() != 1 || box.getMaxY() != 1 || box.getMaxZ() != 1) return false;
                // Open on some side. A server that hides ore tells no game the truth of a block walled in on every side, lava counting as wall;
                // such a block is left alone, because taking the window back says what is really there.
                var world = block.getWorld();
                for (var side : SIDES) {
                    int y = block.getY() + side.getModY();
                    if (y < world.getMinHeight() || y >= world.getMaxHeight() || !world.isChunkLoaded((block.getX() + side.getModX()) >> 4, (block.getZ() + side.getModZ()) >> 4)) continue;
                    var beside = block.getRelative(side);
                    var kind = beside.getType();
                    if (kind.isOccluding() || kind == org.bukkit.Material.LAVA) continue;
                    // A slab is no wall by its kind, but a double one closes that side as stone does, and a server that hides ore counts it so.
                    if (beside.getBlockData() instanceof org.bukkit.block.data.type.Slab slab && slab.getType() == org.bukkit.block.data.type.Slab.Type.DOUBLE) continue;
                    return true;
                }
                return false;
            }
            @Override public void unseen(Player viewer, java.util.Collection<Location> at) {
                // The game's own unseen block, which stands as a wall and which no game can break.
                var nothing = org.bukkit.Material.BARRIER.createBlockData();
                var shown = new HashMap<io.papermc.paper.math.Position, org.bukkit.block.data.BlockData>();
                for (Location block : at) if (loaded(block)) shown.put(io.papermc.paper.math.Position.block(block), nothing);
                if (!shown.isEmpty()) viewer.sendMultiBlockChange(shown);
            }
            @Override public void real(Player viewer, java.util.Collection<Location> at) {
                var shown = new HashMap<io.papermc.paper.math.Position, org.bukkit.block.data.BlockData>();
                for (Location block : at) if (loaded(block)) shown.put(io.papermc.paper.math.Position.block(block), block.getBlock().getBlockData());
                if (!shown.isEmpty()) viewer.sendMultiBlockChange(shown);
            }
            @Override public Location digs(Player player) { return digging.get(player.getUniqueId()); }
            @Override public boolean free(Player player) {
                if (!player.isOnline() || player.isDead() || player.isSleeping()) return false;
                // The game keeps a player's own pockets "open" at all times: anything else is a screen before their eyes.
                var open = player.getOpenInventory().getType();
                return open == org.bukkit.event.inventory.InventoryType.CRAFTING || open == org.bukkit.event.inventory.InventoryType.CREATIVE;
            }
            @Override public boolean bench(Player player, String kind) {
                // No place of its own and no block to stand by: the game's screen, kept open wherever they go.
                switch (kind) {
                    case "stonecutter" -> player.openStonecutter(null, true);
                    case "loom" -> player.openLoom(null, true);
                    case "cartography" -> player.openCartographyTable(null, true);
                    case "grindstone" -> player.openGrindstone(null, true);
                    case "smithing" -> player.openSmithingTable(null, true);
                    default -> player.openWorkbench(null, true);
                }
                // The game hands back a view whether or not anything opened: where another plugin refused the screen it
                // is the player's own pockets. What is open now says what happened.
                return benched(player, kind);
            }
            @Override public boolean benched(Player player, String kind) {
                return player.isOnline() && player.getOpenInventory().getType() == switch (kind) {
                    case "stonecutter" -> org.bukkit.event.inventory.InventoryType.STONECUTTER;
                    case "loom" -> org.bukkit.event.inventory.InventoryType.LOOM;
                    case "cartography" -> org.bukkit.event.inventory.InventoryType.CARTOGRAPHY;
                    case "grindstone" -> org.bukkit.event.inventory.InventoryType.GRINDSTONE;
                    case "smithing" -> org.bukkit.event.inventory.InventoryType.SMITHING;
                    default -> org.bukkit.event.inventory.InventoryType.WORKBENCH;
                };
            }
            @Override public void shut(Player player) { if (player.isOnline()) player.closeInventory(); }
            @Override public double hale(LivingEntity body) {
                var most = body.getAttribute(Attribute.MAX_HEALTH);
                double full = most == null ? 0 : most.getValue();
                return full <= 0 ? 0 : Math.max(0, Math.min(1, body.getHealth() / full));
            }
            @Override public void gauge(Player viewer, LivingEntity of, double share) {
                var color = share > 0.5 ? net.kyori.adventure.bossbar.BossBar.Color.GREEN : share > 0.2 ? net.kyori.adventure.bossbar.BossBar.Color.YELLOW : net.kyori.adventure.bossbar.BossBar.Color.RED;
                var held = gauges.get(viewer.getUniqueId());
                if (held != null && held.of().equals(of.getUniqueId())) { held.bar().progress((float) share); held.bar().color(color); return; }
                if (held != null) viewer.hideBossBar(held.bar());
                // Under the creature's own name, as the viewer's game has it in their own language.
                var bar = net.kyori.adventure.bossbar.BossBar.bossBar(of.name(), (float) share, color, net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_10);
                gauges.put(viewer.getUniqueId(), new Gauged(of.getUniqueId(), bar));
                viewer.showBossBar(bar);
            }
            @Override public void ungauge(Player viewer) {
                var held = gauges.remove(viewer.getUniqueId());
                if (held != null && viewer.isOnline()) viewer.hideBossBar(held.bar());
            }
            @Override public List<Block> burning(Player player, int wide) {
                var here = player.getLocation();
                var world = here.getWorld();
                int x = here.getBlockX(), y = here.getBlockY(), z = here.getBlockZ();
                var found = new ArrayList<Block>();
                for (int dx = -wide; dx <= wide; dx++) for (int dz = -wide; dz <= wide; dz++) {
                    // Never ground that is not there: looking must not make the world fetch it.
                    if (!world.isChunkLoaded((x + dx) >> 4, (z + dz) >> 4)) continue;
                    for (int dy = -wide; dy <= wide; dy++) {
                        if (y + dy < world.getMinHeight() || y + dy >= world.getMaxHeight()) continue;
                        var block = world.getBlockAt(x + dx, y + dy, z + dz);
                        if (org.bukkit.Tag.FIRE.isTagged(block.getType())) found.add(block);
                    }
                }
                found.sort(java.util.Comparator.comparingDouble(block -> block.getLocation().add(0.5, 0.5, 0.5).distanceSquared(here)));
                return found.size() > Bonds.FIRES ? List.copyOf(found.subList(0, Bonds.FIRES)) : found;
            }
            @Override public boolean douse(Block fire) {
                if (!org.bukkit.Tag.FIRE.isTagged(fire.getType())) return false;
                fire.setType(Material.AIR);
                fire.getWorld().spawnParticle(Particle.LARGE_SMOKE, fire.getLocation().add(0.5, 0.4, 0.5), 4, 0.2, 0.2, 0.2, 0.01);
                return true;
            }
            @Override public List<Block> bells(Player player, int wide) {
                var here = player.getLocation();
                var world = here.getWorld();
                int x = here.getBlockX(), y = here.getBlockY(), z = here.getBlockZ();
                var found = new ArrayList<Block>();
                // Asked of the chunks' own lists of such blocks, and never of ground that is not there.
                for (int cx = (x - wide) >> 4; cx <= (x + wide) >> 4; cx++) for (int cz = (z - wide) >> 4; cz <= (z + wide) >> 4; cz++) {
                    if (!world.isChunkLoaded(cx, cz)) continue;
                    for (var state : world.getChunkAt(cx, cz).getTileEntities(block -> block.getType() == Material.BELL, false)) {
                        Block bell = state.getBlock();
                        if (Math.abs(bell.getX() - x) > wide || Math.abs(bell.getY() - y) > wide || Math.abs(bell.getZ() - z) > wide) continue;
                        // One that swings already is being rung.
                        if (state instanceof org.bukkit.block.Bell hung && !hung.isShaking()) found.add(bell);
                    }
                }
                found.sort(java.util.Comparator.comparingDouble(block -> block.getLocation().add(0.5, 0.5, 0.5).distanceSquared(here)));
                return found.size() > Bonds.BELLS ? List.copyOf(found.subList(0, Bonds.BELLS)) : found;
            }
            @Override public boolean ring(Player player, Block bell) {
                // The game's own ringing, which announces itself (BellRingEvent) and is called off where a plugin says so.
                return bell.getType() == Material.BELL && bell.getState(false) instanceof org.bukkit.block.Bell hung && hung.ring(player);
            }
            @Override public int awake(Player player) { return player.getStatistic(org.bukkit.Statistic.TIME_SINCE_REST); }
            @Override public void rested(Player player, int awake) { player.setStatistic(org.bukkit.Statistic.TIME_SINCE_REST, Math.max(0, awake)); }
            @Override public Entity seat(Player player) {
                var at = player.getLocation();
                // Nothing to see, nothing to hit and nothing to save: it carries whoever sits and is gone when they rise.
                var seat = at.getWorld().spawn(at, org.bukkit.entity.BlockDisplay.class, made -> { made.setPersistent(false); made.setInvulnerable(true); made.setGravity(false); });
                if (!seat.isValid() || !seat.addPassenger(player)) { seat.remove(); return null; }
                return seat;
            }
            @Override public boolean upright(Player player) { return player.getPose() == org.bukkit.entity.Pose.STANDING && !player.isInWater(); }
            @Override public boolean seated(Player player, Entity seat) { return seat.isValid() && seat.equals(player.getVehicle()); }
            @Override public void unseat(Entity seat) { seat.remove(); }
            @Override public List<Block> dry(Player player, int wide) {
                var here = player.getLocation();
                var world = here.getWorld();
                int x = here.getBlockX(), y = here.getBlockY(), z = here.getBlockZ();
                var found = new ArrayList<Block>();
                for (int dx = -wide; dx <= wide; dx++) for (int dz = -wide; dz <= wide; dz++) {
                    // Never ground that is not there: looking must not make the world fetch it.
                    if (!world.isChunkLoaded((x + dx) >> 4, (z + dz) >> 4)) continue;
                    // A field lies about where its farmer stands: a little below, as under their feet, and a step up.
                    for (int dy = -2; dy <= 1; dy++) {
                        if (y + dy < world.getMinHeight() || y + dy >= world.getMaxHeight()) continue;
                        var block = world.getBlockAt(x + dx, y + dy, z + dz);
                        if (block.getType() == Material.FARMLAND && block.getBlockData() instanceof org.bukkit.block.data.type.Farmland soil
                                && soil.getMoisture() < soil.getMaximumMoisture()) found.add(block);
                    }
                }
                found.sort(java.util.Comparator.comparingDouble(block -> block.getLocation().add(0.5, 0.5, 0.5).distanceSquared(here)));
                return found.size() > Bonds.PLOTS ? List.copyOf(found.subList(0, Bonds.PLOTS)) : found;
            }
            @Override public boolean soak(Block plot) {
                if (plot.getType() != Material.FARMLAND || !(plot.getBlockData() instanceof org.bukkit.block.data.type.Farmland soil)
                        || soil.getMoisture() >= soil.getMaximumMoisture()) return false;
                soil.setMoisture(soil.getMaximumMoisture());
                // Announced as the game announces a plot that got wet, so that whoever rules on that has their say.
                var wet = plot.getState();
                wet.setBlockData(soil);
                var change = new org.bukkit.event.block.MoistureChangeEvent(plot, wet);
                Bukkit.getPluginManager().callEvent(change);
                if (change.isCancelled()) return false;
                plot.setBlockData(soil, false);
                plot.getWorld().spawnParticle(Particle.SPLASH, plot.getLocation().add(0.5, 1.05, 0.5), 3, 0.25, 0.02, 0.25, 0);
                return true;
            }
            private org.bukkit.DyeColor dyeOf(String colour) {
                try { return org.bukkit.DyeColor.valueOf(colour.toUpperCase(java.util.Locale.ROOT)); } catch (IllegalArgumentException unknown) { return null; }
            }
            @Override public boolean keepable(Player by, LivingEntity body, String way) {
                // The game's own rule for its golden dandelion, as far as a plugin can ask it: young, not of a kind the
                // game will not keep young, and one for whom the keeping is real. A young zombie, piglin or zoglin says
                // it can be kept and cannot (the server answers for them and does nothing), so no monster is. A young
                // sulfur cube is, as by the flower: to the game it grows as any creature does.
                if (body.isDead() || body instanceof org.bukkit.entity.Monster || org.bukkit.Tag.ENTITY_TYPES_CANNOT_BE_AGE_LOCKED.isTagged(body.getType())) return false;
                Boolean kept = kept(body);
                if (kept == null) return false;
                // The game takes no second use of its flower on a creature for two seconds. So neither does this: a
                // flower in the other hand at the same click is not undone a tick later.
                Long set = ageSet.get(body.getUniqueId());
                if (set != null && now - set < AGE_SET) return false;
                return switch (way) { case "young" -> !kept; case "grow" -> kept; default -> true; };
            }
            @Override public Boolean keep(Player by, LivingEntity body) {
                Boolean kept = kept(body);
                if (kept == null) return null;
                boolean keep = !kept;
                // Announced as the game announces its flower's use, with a copy of what is in the hand where the flower would be.
                var asked = new io.papermc.paper.event.player.PlayerToggleEntityAgeLockEvent(by, body, by.getInventory().getItemInMainHand().clone(),
                        org.bukkit.inventory.EquipmentSlot.HAND, keep);
                if (!asked.callEvent() || !body.isValid()) return null;
                // As the game does at every use of its flower: kept or let go, and its youth begun again.
                if (body instanceof org.bukkit.entity.Tadpole tadpole) tadpole.setAgeLock(keep);
                else ((org.bukkit.entity.Ageable) body).setAgeLock(keep);
                if (!Boolean.valueOf(keep).equals(kept(body))) return null;
                if (body instanceof org.bukkit.entity.Tadpole tadpole) tadpole.setAge(0);
                else ((org.bukkit.entity.Ageable) body).setAge(body instanceof org.bukkit.entity.Sniffer ? -48000 : -24000);
                // As the game does for a creature its flower keeps young: the world does not let go of it.
                if (keep) body.setRemoveWhenFarAway(false);
                return keep;
            }
            @Override public boolean stash(Player player) {
                player.openInventory(player.getEnderChest());
                // As with a bench: what is open now says what happened, whatever another plugin made of it.
                return player.isOnline() && player.getOpenInventory().getType() == org.bukkit.event.inventory.InventoryType.ENDER_CHEST;
            }
            @Override public boolean borne(Player player) { return player.isInsideVehicle(); }
            @Override public void crumb(Player viewer, Location at, boolean bright) {
                var over = at.clone().add(0, 0.35, 0);
                if (bright) viewer.spawnParticle(Particle.END_ROD, over, 1, 0, 0, 0, 0);
                else viewer.spawnParticle(Particle.DUST, over, 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(190, 225, 255), 0.7f));
            }
            @Override public boolean courtable(org.bukkit.entity.Animals body) {
                // The game's own rules for a hand with food, as far as a plugin can ask them. A monster that can be bred
                // (a hoglin) has one more, which cannot be asked, and is left out as it is from every tending.
                if (body.isDead() || body instanceof org.bukkit.entity.Enemy || CHILDLESS.contains(body.getType().getKey().getKey())) return false;
                if (body.getAge() != 0 || body.isLoveMode()) return false;
                if (body instanceof org.bukkit.entity.Turtle turtle && turtle.hasEgg()) return false;
                if (body instanceof org.bukkit.entity.Armadillo armadillo && armadillo.getState() != org.bukkit.entity.Armadillo.State.IDLE) return false;
                // One that is frightened or lies on its back takes no food.
                if (body instanceof org.bukkit.entity.Panda panda && (panda.isScared() || panda.isOnBack())) return false;
                // Food given to a wild one tames it and to a hurt one heals it, and neither wants young.
                if (body instanceof org.bukkit.entity.Ocelot ocelot && !ocelot.isTrusting()) return false;
                if (body instanceof org.bukkit.entity.Tameable pet) {
                    var most = body.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                    if (!pet.isTamed() || most != null && body.getHealth() < most.getValue()) return false;
                }
                // A horse that carries somebody finds no partner.
                return !(body instanceof org.bukkit.entity.AbstractHorse) || body.getPassengers().isEmpty() && !body.isInsideVehicle();
            }
            @Override public List<org.bukkit.entity.Animals> mates(org.bukkit.entity.Animals body) {
                var found = new ArrayList<org.bukkit.entity.Animals>();
                for (Entity near : body.getNearbyEntities(Bonds.COURTING, Bonds.COURTING, Bonds.COURTING))
                    if (near.getType() == body.getType() && near instanceof org.bukkit.entity.Animals other && near.isValid() && courtable(other)) found.add(other);
                return found;
            }
            @Override public boolean court(Player by, org.bukkit.entity.Animals body) {
                // Announced as the game announces an animal that was fed: setting the mood itself says nothing to anybody.
                var asked = new org.bukkit.event.entity.EntityEnterLoveModeEvent(body, by, IN_LOVE);
                if (!asked.callEvent() || !body.isValid()) return false;
                body.setLoveModeTicks(Math.max(0, asked.getTicksInLove()));
                body.setBreedCause(by.getUniqueId());
                body.playEffect(org.bukkit.EntityEffect.LOVE_HEARTS);
                return body.isLoveMode();
            }
            @Override public Location afloat(Player player, int under) {
                if (!player.isInWater() || player.isInsideVehicle() || player.isGliding() || player.isFlying() || player.isSleeping()
                        || player.getGameMode() == GameMode.SPECTATOR) return null;
                var at = player.getLocation();
                Block top = at.getBlock();
                for (int up = 0; up < under && top.getRelative(org.bukkit.block.BlockFace.UP).getType() == Material.WATER; up++) top = top.getRelative(org.bukkit.block.BlockFace.UP);
                if (top.getType() != Material.WATER || !top.getRelative(org.bukkit.block.BlockFace.UP).getType().isAir()) return null;
                var world = at.getWorld();
                double surface = top.getY() + world.getFluidData(top.getLocation()).computeHeight(top.getLocation());
                // A boat is less than a block and a half wide and a little over half a block high.
                var room = new org.bukkit.util.BoundingBox(at.getX() - 0.6875, surface - 0.1, at.getZ() - 0.6875, at.getX() + 0.6875, surface + 0.4625, at.getZ() + 0.6875);
                // And whoever sits in it is up to a block and three quarters above the water.
                var body = new org.bukkit.util.BoundingBox(at.getX() - 0.3, surface, at.getZ() - 0.3, at.getX() + 0.3, surface + 1.75, at.getZ() + 0.3);
                return world.hasCollisionsIn(room) || world.hasCollisionsIn(body) ? null : new Location(world, at.getX(), surface - 0.1, at.getZ(), at.getYaw(), 0);
            }
            @Override public Entity boat(Player player, Location at, String wood) {
                var kind = org.bukkit.entity.EntityType.valueOf(wood.equals("bamboo") ? "BAMBOO_RAFT" : wood.toUpperCase(java.util.Locale.ROOT) + "_BOAT").getEntityClass();
                var boat = at.getWorld().createEntity(at, kind);
                // Not to be hurt, so nobody breaks a boat for the taking out of it; not kept, so a stopped server has none.
                boat.setPersistent(false); boat.setInvulnerable(true);
                boat.getPersistentDataContainer().set(SKIFF, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                // Announced as the game announces a boat somebody sets down.
                if (!new org.bukkit.event.entity.EntityPlaceEvent(boat, player, at.getBlock(), org.bukkit.block.BlockFace.UP, EquipmentSlot.HAND).callEvent()) return null;
                launching = true;
                try { at.getWorld().addEntity(boat); } finally { launching = false; }
                if (!boat.isValid() || !boat.addPassenger(player)) { boat.remove(); return null; }
                return boat;
            }
            @Override public void sink(Entity boat) { away(boat); }
            @Override public List<org.bukkit.entity.ArmorStand> stands(Player player, int wide) {
                // Whoever plays in adventure mode looks at what others built and moves nothing of it.
                if (player.getGameMode() == GameMode.ADVENTURE) return List.of();
                var here = player.getLocation();
                var found = new ArrayList<org.bukkit.entity.ArmorStand>();
                for (Entity near : player.getNearbyEntities(wide, wide, wide))
                    if (near instanceof org.bukkit.entity.ArmorStand stand && stand.isValid() && stand.isVisible() && !stand.isMarker() && !stand.isInvulnerable()
                            && stand.getLocation().distanceSquared(here) <= (double) wide * wide) found.add(stand);
                return found;
            }
            private org.bukkit.util.EulerAngle turned(double[] angles, int limb) {
                return new org.bukkit.util.EulerAngle(Math.toRadians(angles[3 * limb]), Math.toRadians(angles[3 * limb + 1]), Math.toRadians(angles[3 * limb + 2]));
            }
            @Override public double[] posture(org.bukkit.entity.ArmorStand stand) {
                var limbs = List.of(stand.getHeadPose(), stand.getBodyPose(), stand.getLeftArmPose(), stand.getRightArmPose(), stand.getLeftLegPose(), stand.getRightLegPose());
                double[] angles = new double[18];
                for (int limb = 0; limb < limbs.size(); limb++) {
                    angles[3 * limb] = Math.toDegrees(limbs.get(limb).getX());
                    angles[3 * limb + 1] = Math.toDegrees(limbs.get(limb).getY());
                    angles[3 * limb + 2] = Math.toDegrees(limbs.get(limb).getZ());
                }
                return angles;
            }
            @Override public void posture(org.bukkit.entity.ArmorStand stand, double[] angles) {
                stand.setHeadPose(turned(angles, 0)); stand.setBodyPose(turned(angles, 1));
                stand.setLeftArmPose(turned(angles, 2)); stand.setRightArmPose(turned(angles, 3));
                stand.setLeftLegPose(turned(angles, 4)); stand.setRightLegPose(turned(angles, 5));
            }
            /** What is kept with a stand that struck a pose: how it stood before, and the pose. */
            private double[][] stance(org.bukkit.entity.ArmorStand stand) {
                var kept = stand.getPersistentDataContainer().get(STANCE, org.bukkit.persistence.PersistentDataType.LIST.floats());
                if (kept == null || kept.size() != 36) return null;
                double[][] stance = new double[2][18];
                for (int at = 0; at < 36; at++) stance[at / 18][at % 18] = kept.get(at);
                return stance;
            }
            @Override public void strike(org.bukkit.entity.ArmorStand stand, double[] pose, boolean turning) {
                var known = stance(stand);
                double[] now = posture(stand);
                // Somebody has arranged it since: that is what it goes back to.
                double[] before = known != null && (turning || Bonds.same(now, known[1])) ? known[0] : now;
                var kept = new ArrayList<Float>(36);
                for (double angle : before) kept.add((float) angle);
                for (double angle : pose) kept.add((float) angle);
                stand.getPersistentDataContainer().set(STANCE, org.bukkit.persistence.PersistentDataType.LIST.floats(), kept);
                if (stand.hasArms()) return;
                stand.setArms(true);
                stand.getPersistentDataContainer().set(LENT_ARMS, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            }
            @Override public double[] before(org.bukkit.entity.ArmorStand stand) {
                var known = stance(stand);
                return known == null ? Bonds.atEase() : known[0];
            }
            @Override public void eased(org.bukkit.entity.ArmorStand stand) {
                var data = stand.getPersistentDataContainer();
                data.remove(STANCE);
                var held = stand.getEquipment();
                if (!data.has(LENT_ARMS) || !held.getItemInMainHand().isEmpty() || !held.getItemInOffHand().isEmpty()) return;
                stand.setArms(false);
                data.remove(LENT_ARMS);
            }
            @Override public boolean dyeable(Player by, LivingEntity body, String colour) {
                var dye = dyeOf(colour);
                if (dye == null || body.isDead()) return false;
                if (body instanceof org.bukkit.entity.Sheep sheep) return !sheep.isSheared() && sheep.getColor() != dye;
                if (body instanceof org.bukkit.entity.Wolf wolf) return wolf.isTamed() && by.getUniqueId().equals(wolf.getOwnerUniqueId()) && wolf.getCollarColor() != dye;
                if (body instanceof org.bukkit.entity.Cat cat) return cat.isTamed() && by.getUniqueId().equals(cat.getOwnerUniqueId()) && cat.getCollarColor() != dye;
                return false;
            }
            @Override public boolean dye(Player by, LivingEntity body, String colour) {
                var dye = dyeOf(colour);
                if (dye == null) return false;
                // Announced as the game announces a creature dyed by hand.
                var dyed = body instanceof org.bukkit.entity.Sheep sheep ? new org.bukkit.event.entity.SheepDyeWoolEvent(sheep, dye, by)
                        : new io.papermc.paper.event.entity.EntityDyeEvent(body, dye, by);
                Bukkit.getPluginManager().callEvent(dyed);
                if (dyed.isCancelled()) return false;
                if (body instanceof org.bukkit.entity.Sheep sheep) sheep.setColor(dyed.getColor());
                else if (body instanceof org.bukkit.entity.Wolf wolf) wolf.setCollarColor(dyed.getColor());
                else if (body instanceof org.bukkit.entity.Cat cat) cat.setCollarColor(dyed.getColor());
                else return false;
                return true;
            }
            @Override public boolean restful(Location place) {
                if (!place.isWorldLoaded()) return false;
                var world = place.getWorld();
                double x = place.getX(), y = place.getY(), z = place.getZ(), half = 0.29, whole = 0.3;
                if (y < world.getMinHeight() + 1 || y + 2 > world.getMaxHeight() || !world.getWorldBorder().isInside(place)) return false;
                // Asked of the blocks of the place's own world, not of a body: whoever is asked about may lie dead in another.
                // A body is stopped by what a slightly narrower one would touch, and hurt or wetted by every cell its full width reaches into.
                var body = new BoundingBox(x - half, y + 0.01, z - half, x + half, y + 1.8, z + half);
                var reach = new BoundingBox(x - whole, y, z - whole, x + whole, y + 1.8, z + whole);
                var under = new BoundingBox(x - half, y - 0.1, z - half, x + half, y - 0.001, z + half);
                // Water counts where it stands higher than the feet, as the game counts it: not in the ditch beside the farmland or the path stood on.
                for (Block in : within(world, reach)) if (wet(in) && in.getY() + 8.0 / 9 > y || harms(in.getType()) || touches(in, body)) return false;
                boolean ground = false;
                // A fence or a wall carries whoever stands on it from the cell below the one under their feet.
                for (Block below : within(world, new BoundingBox(x - whole, y - 0.6, z - whole, x + whole, y - 0.001, z + whole))) {
                    if (!touches(below, under)) continue;
                    if (harms(below.getType())) return false;
                    ground = true;
                }
                return ground;
            }
            private List<Block> within(World world, BoundingBox box) {
                var found = new ArrayList<Block>();
                for (int bx = (int) Math.floor(box.getMinX()); bx <= (int) Math.floor(box.getMaxX()); bx++)
                    for (int by = (int) Math.floor(box.getMinY()); by <= (int) Math.floor(box.getMaxY()); by++)
                        for (int bz = (int) Math.floor(box.getMinZ()); bz <= (int) Math.floor(box.getMaxZ()); bz++) found.add(world.getBlockAt(bx, by, bz));
                return found;
            }
            /** Whether the block's own shape, as a body is stopped by it, reaches into the box. */
            private boolean touches(Block block, BoundingBox box) {
                if (block.isPassable()) return false;
                var local = box.clone().shift(-block.getX(), -block.getY(), -block.getZ());
                for (BoundingBox part : block.getCollisionShape().getBoundingBoxes()) if (part.overlaps(local)) return true;
                return false;
            }
            private boolean wet(Block block) {
                // Kelp and seagrass are water all through, though the game calls them neither a liquid nor waterlogged.
                Material what = block.getType();
                return block.isLiquid() || what == Material.KELP || what == Material.KELP_PLANT || what == Material.SEAGRASS || what == Material.TALL_SEAGRASS
                        || block.getBlockData() instanceof org.bukkit.block.data.Waterlogged soaked && soaked.isWaterlogged();
            }
            private boolean harms(Material what) {
                return org.bukkit.Tag.FIRE.isTagged(what) || org.bukkit.Tag.CAMPFIRES.isTagged(what) || what == Material.MAGMA_BLOCK || what == Material.CACTUS
                        || what == Material.SWEET_BERRY_BUSH || what == Material.WITHER_ROSE || what == Material.POWDER_SNOW || what == Material.POINTED_DRIPSTONE
                        || what == Material.NETHER_PORTAL || what == Material.END_PORTAL || what == Material.END_GATEWAY || what == Material.COBWEB;
            }
            @Override public double apart(Player player, Location place) {
                if (!place.isWorldLoaded() || !place.getWorld().equals(player.getWorld())) return Double.POSITIVE_INFINITY;
                return place.distance(player.getLocation());
            }
            @Override public void wisp(Player viewer, Location at) {
                viewer.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at.clone().add(0, 0.2, 0), 0, 0, 1, 0, 0.04);
            }
            @Override public boolean afoot(Player player) {
                return !player.isInsideVehicle() && !player.isFlying() && !player.isGliding() && !player.isSwimming() && !player.isSleeping()
                        && ((Entity) player).isOnGround();
            }
            @Override public boolean borderMoves(Player player) {
                var seen = borderSeen.get(player.getWorld().getUID());
                return seen != null && now - seen.since < BORDER_STILL;
            }
            @Override public boolean tintTaken(Player player) {
                var theirs = player.getWorldBorder();
                return theirs != null && theirs != borders.get(player.getUniqueId());
            }
        };
    }
}
