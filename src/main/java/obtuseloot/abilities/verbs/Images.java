package obtuseloot.abilities.verbs;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pictures of what is or was (2026-12-30): a ghost of the holder that goes the last of their way again, the land around
 * them as a model that would stand on a table, and the blocks that were lost, where they stood. All of them are made of
 * the game's own display things, which nobody can touch, hit or stand on, and which change nothing in the world.
 *
 * <p>Each begins and ends where it can be seen, ends by itself, and ends at once when its holder leaves, dies or goes
 * to another world, or the plugin stops. None is saved, so a server that stops without warning leaves none behind.
 *
 * <p>As with {@link Stage}, nothing here decides whether something may begin: whoever calls has asked.
 */
public final class Images {
    /** What begins and ends here, for whoever shows and sounds it. */
    public enum Cue { GHOST, GHOST_OVER, MODEL, MODEL_OVER, RUINS, RUINS_OVER, MENDED }

    /** A box beside a place: its least corner, counted from there, and how far it goes. */
    public record Box(double x, double y, double z, double wide, double tall, double deep) {
        /** The same box as it lies before it has risen and after it has sunk. */
        Box flat() { return new Box(x, y, z, wide, FLAT, deep); }
        /** The box drawn together into its own middle. */
        Box speck() { return new Box(x + wide / 2, y + tall / 2, z + deep / 2, FLAT, FLAT, FLAT); }
    }
    /** The top of one column of the land: how high it lies, and what is seen there. */
    public record Top(int y, BlockData look) { }

    /** What only a running server can do. Tests supply their own. */
    public interface Server {
        /** Shown and sounded for whoever is near and may know the player is there. */
        void cue(Player source, Location at, Cue cue, double tall);
        /** A faint wisp there, for that player's eyes alone. */
        void wisp(Player viewer, Location at);
        /** Everybody on the server. */
        Collection<? extends Player> players();
        /** Whoever is near enough to see what is shown there on the player's account, the player among them. */
        Collection<Player> near(Player source, Location at);
        /** Whether the player has an ability on that sends a ghost over their way. */
        boolean retraces(Player player);
        /** Whether the player looks from elsewhere on an item's account: where their eyes are is no part of their way. */
        boolean away(Player player);
        /** Whether nothing stands in that block, or only what gives way to a block put there, such as grass or water; false where the world is asleep. */
        boolean open(Location at);
        /** Whether that is a block one would miss: something solid, and no flower, torch or water. */
        boolean solid(BlockData look);
        /** Whether a thing could be seen there: nothing solid is in that block, or it ends below that place. False where the world is asleep. */
        boolean clear(Location at);
        /** The head of the player there, looking where that place looks, faintly outlined; seen by nobody yet. Null when there can be none. */
        Entity ghost(Player of, Location eyes);
        /** The ghost glides there within {@link #EVERY} ticks. False when it is gone, or the world there is asleep. */
        boolean glide(Entity ghost, Location eyes);
        /** The tops of a square of columns around that place, {@link #CELLS} each way over twice {@code far} blocks; null where the world is asleep or empty. */
        Top[][] land(Location middle, int far);
        /** A block of that look filling that box beside that place; seen by nobody yet. Null when there can be none. */
        Entity piece(Location at, BlockData look, Box box);
        /** It changes to that box within that many ticks. */
        void shape(Entity piece, Box box, int ticks);
        /** The head of the player, that small, that far beside that place; seen by nobody yet. Null when there can be none. */
        Entity figure(Player of, Location at, double x, double y, double z, double size);
        /** It is moved to there, still beside the same place, within that many ticks, looking where the player looks. */
        void place(Entity figure, Player of, double x, double y, double z, double size, int ticks);
        void show(Player viewer, Entity thing);
        void hide(Player viewer, Entity thing);
        /** It is out of the world, if it was in it. */
        void remove(Entity thing);
    }

    private static Images live;
    /** Null where there is no server: then none of these can be shown. */
    public static Images live() { return live; }
    /** Whatever an earlier one kept up ends first. */
    public static Images start(Server server) {
        if (live != null) live.stop();
        live = new Images(server);
        return live;
    }

    private final Server server;
    private long now;
    private Images(Server server) { this.server = Objects.requireNonNull(server); }

    void tick() {
        now++;
        if (now % 20 == 0) keepers();
        if (now % EVERY == 0) remember();
        ghosts();
        pictures(models); pictures(ruins);
    }
    /** Everything is gone at once, and nothing is remembered. */
    void stop() {
        for (var ghost : ghosts.values()) server.remove(ghost.shown);
        for (var picture : models.values()) clear(picture);
        for (var picture : ruins.values()) clear(picture);
        ghosts.clear(); models.clear(); ruins.clear(); keepers.clear(); ways.clear(); lost.clear();
        if (live == this) live = null;
    }
    /** The player died or went to another world: nothing shown on their account goes on. What was lost stays lost, and is remembered. */
    void ended(Player player) {
        UUID id = player.getUniqueId();
        ways.remove(id);
        var ghost = ghosts.remove(id); if (ghost != null) server.remove(ghost.shown);
        var model = models.remove(id); if (model != null) clear(model);
        var ruin = ruins.remove(id); if (ruin != null) clear(ruin);
    }
    /** The player left the server. */
    void gone(Player player) { ended(player); keepers.remove(player); lost.remove(player.getUniqueId()); }

    // ------------------------------------------------------------------ the way one came, gone again

    /** A place is kept this often, in ticks, and a ghost goes from one to the next in the same time. */
    public static final int EVERY = 4;
    /** The longest a ghost goes back, in seconds; how far from where it sets out the way has to have led, in blocks; and how far off a way may begin. */
    public static final int LONGEST = 30;
    static final double SHORTEST = 4, SIGHT = 48;
    /** Whoever is this far from where they were within {@link #EVERY} ticks did not go there but was taken there. */
    static final double TAKEN = 16;
    private static final int KEPT = LONGEST * 20 / EVERY + 1;
    private final Set<Player> keepers = new LinkedHashSet<>();
    /** Where somebody's eyes were, which is what a ghost shows, and where their feet were, which says whether they went anywhere: a crouch is no way. */
    private record Step(Location eyes, Location feet) { }
    /** Where each keeper was, the oldest first. */
    private final Map<UUID, ArrayDeque<Step>> ways = new HashMap<>();
    /** Only the way of those who have an ability on that could use it is kept. */
    private void keepers() {
        keepers.clear();
        for (Player player : server.players()) if (server.retraces(player)) keepers.add(player);
        if (ways.size() > keepers.size()) { var ids = new HashSet<UUID>(); for (Player player : keepers) ids.add(player.getUniqueId()); ways.keySet().retainAll(ids); }
    }
    private void remember() {
        for (Player player : keepers) {
            if (!player.isOnline() || player.isDead()) { ways.remove(player.getUniqueId()); continue; }
            if (server.away(player)) continue;
            var way = ways.computeIfAbsent(player.getUniqueId(), first -> new ArrayDeque<>());
            var here = player.getLocation();
            var last = way.peekLast();
            // From there on they are somebody who has just arrived: a ghost does not go through a portal or a pearl.
            if (last != null && (!Objects.equals(last.feet.getWorld(), here.getWorld()) || last.feet.distanceSquared(here) > TAKEN * TAKEN)) way.clear();
            way.addLast(new Step(player.getEyeLocation(), here));
            while (way.size() > KEPT) way.removeFirst();
        }
    }
    /**
     * Where the player's eyes were in the last so many seconds, the oldest first: from the moment they first moved to
     * the last, and no more of it than began within sight of where they are. Empty when they were never {@link #SHORTEST}
     * blocks from where that begins: crouching, jumping and shuffling on one spot are no way, and up a ladder is.
     */
    public List<Location> way(Player player, int seconds) {
        var kept = ways.get(player.getUniqueId());
        if (kept == null) return List.of();
        var here = player.getLocation();
        var way = new ArrayDeque<Step>();
        for (var each = kept.descendingIterator(); each.hasNext() && way.size() <= seconds * 20 / EVERY;) {
            var then = each.next();
            if (!Objects.equals(then.feet.getWorld(), here.getWorld()) || then.feet.distanceSquared(here) > SIGHT * SIGHT) break;
            way.addFirst(then);
        }
        var gone = new ArrayList<>(way);
        while (gone.size() > 1 && still(gone.get(0), gone.get(1))) gone.removeFirst();
        while (gone.size() > 1 && still(gone.get(gone.size() - 1), gone.get(gone.size() - 2))) gone.removeLast();
        for (Step step : gone) if (step.feet.distanceSquared(gone.getFirst().feet) >= SHORTEST * SHORTEST) return gone.stream().map(Step::eyes).toList();
        return List.of();
    }
    private static boolean still(Step one, Step other) { return one.feet.distanceSquared(other.feet) < 0.01; }

    private static final class Ghost {
        final Player player; final List<Location> way; final Entity shown; final long began;
        int at;
        Ghost(Player player, List<Location> way, Entity shown, long began) { this.player = player; this.way = way; this.shown = shown; this.began = began; }
    }
    private final Map<UUID, Ghost> ghosts = new HashMap<>();
    /** Whether a ghost of the player is on its way. */
    public boolean haunted(Player player) { return ghosts.containsKey(player.getUniqueId()); }
    /** A ghost of the player goes that way, for their eyes alone, as fast as they went it. */
    public void ghost(Player player, List<Location> way) {
        if (haunted(player) || !player.isOnline() || player.isDead() || way.size() < 2) return;
        var shown = server.ghost(player, way.getFirst());
        if (shown == null) return;
        server.show(player, shown);
        ghosts.put(player.getUniqueId(), new Ghost(player, way, shown, now));
        server.cue(player, player.getLocation(), Cue.GHOST, player.getHeight());
    }
    private void ghosts() {
        for (var each = ghosts.values().iterator(); each.hasNext();) {
            var ghost = each.next();
            if ((now - ghost.began) % EVERY != 0) continue;
            // It is at the last place when it has had the time to get there.
            boolean there = ++ghost.at >= ghost.way.size();
            if (!there && ghost.player.isOnline() && server.glide(ghost.shown, ghost.way.get(ghost.at))) { server.wisp(ghost.player, ghost.way.get(ghost.at - 1)); continue; }
            each.remove();
            server.remove(ghost.shown);
            if (ghost.player.isOnline()) server.wisp(ghost.player, ghost.way.get(Math.min(ghost.at, ghost.way.size()) - 1));
            if (ghost.player.isOnline()) server.cue(ghost.player, ghost.player.getLocation(), Cue.GHOST_OVER, ghost.player.getHeight());
        }
    }

    // ------------------------------------------------------------------ pictures made of small blocks

    /** How thin a piece is before it has risen, in blocks: nothing at all would be drawn inside out. */
    static final double FLAT = 0.001;
    /** Pieces appear this many a tick, from the middle outward, rise and sink within so many ticks, and there are never more than so many on the server. */
    static final int A_TICK = 24, RISES = 8, MOST = 2048;
    /** What stands there is looked over this often, in ticks. */
    static final int LOOKED_OVER = 10;
    private static final class Part {
        final Location at; final Box box; final BlockData look;
        Entity shown; long laid;
        Part(Location at, Box box, BlockData look) { this.at = at; this.box = box; this.look = look; }
    }
    private static final class Picture {
        final Player player; final Location at; final List<Part> parts; final long until; final double leaves; final Cue ends;
        /** The land it is a model of, or null when it shows what was lost. */
        final Land land;
        final Set<Player> seen = new LinkedHashSet<>();
        /** How many pieces have been laid, and how many of those have begun to rise. */
        int laid, risen;
        Entity figure;
        /** Where the figure was last told to stand and to look. */
        double x, y, z; float yaw;
        /** When what has sunk is taken away; -1 while it stands. */
        long over = -1;
        Picture(Player player, Location at, List<Part> parts, long until, double leaves, Cue ends, Land land) {
            this.player = player; this.at = at; this.parts = parts; this.until = until; this.leaves = leaves; this.ends = ends; this.land = land;
        }
    }
    private final Map<UUID, Picture> models = new HashMap<>(), ruins = new HashMap<>();
    /** Whether so many more pieces have room on the server. */
    private boolean room(int more) {
        int pieces = more;
        for (var picture : models.values()) pieces += picture.parts.size();
        for (var picture : ruins.values()) pieces += picture.parts.size();
        return pieces <= MOST;
    }
    private void pictures(Map<UUID, Picture> kept) {
        for (var each = kept.values().iterator(); each.hasNext();) {
            var picture = each.next();
            if (picture.over >= 0) { if (now >= picture.over) { clear(picture); each.remove(); } continue; }
            Player player = picture.player;
            if (now >= picture.until || !player.isOnline() || !Objects.equals(player.getWorld(), picture.at.getWorld())
                    || player.getLocation().distanceSquared(picture.at) > picture.leaves * picture.leaves) { sink(picture); continue; }
            rise(picture);
            if (now % LOOKED_OVER != 0) continue;
            if (picture.land != null) { watched(picture, server.near(player, picture.at)); stand(picture); }
            else if (mended(picture)) sink(picture);
        }
    }
    /** The next pieces are laid flat, and those that were laid a moment ago rise: a game shows a change only of what it has seen before. */
    private void rise(Picture picture) {
        while (picture.risen < picture.laid && now - picture.parts.get(picture.risen).laid >= 2) {
            var part = picture.parts.get(picture.risen++);
            if (part.shown != null) server.shape(part.shown, part.box, RISES);
        }
        for (int laid = 0; laid < A_TICK && picture.laid < picture.parts.size(); laid++) {
            var part = picture.parts.get(picture.laid++);
            part.laid = now;
            part.shown = server.piece(part.at, part.look, picture.land != null ? part.box.flat() : part.box.speck());
            if (part.shown != null) for (Player viewer : picture.seen) server.show(viewer, part.shown);
        }
    }
    private void sink(Picture picture) {
        for (int at = 0; at < picture.laid; at++) {
            var part = picture.parts.get(at);
            if (part.shown != null) server.shape(part.shown, picture.land != null ? part.box.flat() : part.box.speck(), RISES);
        }
        if (picture.figure != null) { server.remove(picture.figure); picture.figure = null; }
        picture.over = now + RISES + 1;
        if (picture.player.isOnline()) server.cue(picture.player, picture.at, picture.ends, 1);
    }
    private void clear(Picture picture) {
        for (var part : picture.parts) if (part.shown != null) { server.remove(part.shown); part.shown = null; }
        if (picture.figure != null) { server.remove(picture.figure); picture.figure = null; }
        picture.seen.clear();
    }
    /** Whoever has come near sees it from now on, and whoever is gone, or may no longer know the holder is there, does not. */
    private void watched(Picture picture, Collection<Player> near) {
        for (Player viewer : near) if (picture.seen.add(viewer)) each(picture, thing -> server.show(viewer, thing));
        picture.seen.removeIf(viewer -> {
            if (near.contains(viewer)) return false;
            if (viewer.isOnline()) each(picture, thing -> server.hide(viewer, thing));
            return true;
        });
    }
    private static void each(Picture picture, java.util.function.Consumer<Entity> does) {
        for (int at = 0; at < picture.laid; at++) if (picture.parts.get(at).shown != null) does.accept(picture.parts.get(at).shown);
        if (picture.figure != null) does.accept(picture.figure);
    }

    // ------------------------------------------------------------------ the land as a model

    /** A model has so many columns each way, is so many blocks wide, and never taller than this. */
    public static final int CELLS = 16;
    static final double WIDE = 1.6, TALLEST = 1.6;
    /** How far from it its holder may go before it is taken away, and how big their own figure on it is. */
    static final double LEFT = 16, FIGURE = 0.18;
    /** The land a model is of: the middle, how far it reaches, each column's height on the model. */
    record Land(double x, double z, int far, double[][] tall) { }
    /** Pieces of a model, and how tall each column of it is. */
    record Model(List<Box> boxes, List<BlockData> looks, double[][] tall) { }
    /**
     * The model of that land, around a middle on the table: neighbouring columns that are alike are one piece. The
     * heights keep their proportion to the width unless that would make it taller than {@link #TALLEST}.
     */
    static Model model(Top[][] land, int far) {
        int least = Integer.MAX_VALUE, most = Integer.MIN_VALUE;
        for (Top[] row : land) for (Top top : row) if (top != null) { least = Math.min(least, top.y); most = Math.max(most, top.y); }
        var boxes = new ArrayList<Box>();
        var looks = new ArrayList<BlockData>();
        var tall = new double[CELLS][CELLS];
        if (least > most) return new Model(boxes, looks, tall);
        double cell = WIDE / CELLS, unit = Math.min(WIDE / (2 * far), TALLEST / (most - least + 2));
        for (int x = 0; x < CELLS; x++) for (int z = 0; z < CELLS; z++) if (land[x][z] != null) tall[x][z] = (land[x][z].y - least + 2) * unit;
        var done = new boolean[CELLS][CELLS];
        for (int x = 0; x < CELLS; x++) for (int z = 0; z < CELLS; z++) {
            Top top = land[x][z];
            if (top == null || done[x][z]) continue;
            int deep = 1;
            while (z + deep < CELLS && !done[x][z + deep] && top.equals(land[x][z + deep])) deep++;
            int wide = 1;
            for (boolean same = true; same && x + wide < CELLS; ) {
                for (int step = 0; step < deep && same; step++) same = !done[x + wide][z + step] && top.equals(land[x + wide][z + step]);
                if (same) wide++;
            }
            for (int dx = 0; dx < wide; dx++) for (int dz = 0; dz < deep; dz++) done[x + dx][z + dz] = true;
            boxes.add(new Box(x * cell - WIDE / 2, 0, z * cell - WIDE / 2, wide * cell, tall[x][z], deep * cell));
            looks.add(top.look);
        }
        return new Model(boxes, looks, tall);
    }
    public boolean modelled(Player player) { return models.containsKey(player.getUniqueId()); }
    /**
     * Where a model would stand before the player: a step away, as high as a table, or on the ground there where that is a
     * block higher than theirs, as it is uphill. Null where something is in its place or between it and them, such as a
     * wall they stand at.
     */
    public Location table(Player player) {
        if (!player.isOnline() || player.isDead()) return null;
        var here = player.getLocation();
        double yaw = Math.toRadians(here.getYaw());
        for (double up : new double[] {0.7, 1.1}) {
            Location at = null;
            for (double off : new double[] {0.4, 0.9, 1.4, 1.9}) {
                at = new Location(here.getWorld(), here.getX() - Math.sin(yaw) * off, here.getY() + up, here.getZ() + Math.cos(yaw) * off);
                // Above it nothing may be, however thin: what ends below that place would still run through the model.
                var over = at.clone().add(0, 1, 0);
                over.setY(over.getBlockY());
                if (!server.clear(at) || !server.clear(over)) { at = null; break; }
            }
            if (at != null) return at;
        }
        return null;
    }
    /** The land around the player as far as {@code far} blocks each way; null where there is none to show, or no room on the server for another model. */
    public Top[][] land(Player player, int far) {
        if (!room(CELLS * CELLS)) return null;
        var land = server.land(player.getLocation(), far);
        if (land != null) for (Top[] row : land) for (Top top : row) if (top != null) return land;
        return null;
    }
    /** That land stands at that place as a small model, for whoever is near to see, and the player's own small head where they are on it. */
    public void model(Player player, Location at, Top[][] land, int far, long ticks) {
        if (modelled(player) || !player.isOnline() || player.isDead()) return;
        var model = model(land, far);
        var parts = new ArrayList<Part>();
        for (int piece = 0; piece < model.boxes.size(); piece++) parts.add(new Part(at, model.boxes.get(piece), model.looks.get(piece)));
        parts.sort(java.util.Comparator.comparingDouble(part -> Math.hypot(part.box.x + part.box.wide / 2, part.box.z + part.box.deep / 2)));
        var middle = player.getLocation();
        var picture = new Picture(player, at, parts, now + ticks, LEFT, Cue.MODEL_OVER, new Land(middle.getX(), middle.getZ(), far, model.tall));
        picture.seen.addAll(server.near(player, at));
        models.put(player.getUniqueId(), picture);
        server.cue(player, at, Cue.MODEL, 1);
    }
    /** The holder's small head stands where they are on the model, once the land has risen under it. */
    private void stand(Picture picture) {
        if (picture.risen < picture.parts.size()) return;
        var land = picture.land;
        var here = picture.player.getLocation();
        double x = (here.getX() - land.x) * WIDE / (2 * land.far), z = (here.getZ() - land.z) * WIDE / (2 * land.far), edge = WIDE / 2 - 0.001;
        x = Math.clamp(x, -edge, edge); z = Math.clamp(z, -edge, edge);
        double y = land.tall[(int) ((x + WIDE / 2) * CELLS / WIDE)][(int) ((z + WIDE / 2) * CELLS / WIDE)];
        // Told the same again, a game begins its last move once more: the figure would jump back and go there again.
        boolean there = picture.figure != null && x == picture.x && y == picture.y && z == picture.z && here.getYaw() == picture.yaw;
        picture.x = x; picture.y = y; picture.z = z; picture.yaw = here.getYaw();
        if (there) return;
        if (picture.figure != null) { server.place(picture.figure, picture.player, x, y, z, FIGURE, LOOKED_OVER); return; }
        picture.figure = server.figure(picture.player, picture.at, x, y, z, FIGURE);
        if (picture.figure != null) for (Player viewer : picture.seen) server.show(viewer, picture.figure);
    }

    // ------------------------------------------------------------------ what stood here

    /**
     * A block that is no more: where, what, and since when. The world by its number: worlds come and go on some servers,
     * and what is asked of a place in one that is gone fails.
     */
    public record Lost(UUID world, int x, int y, int z, BlockData was, long since) {
        Location at(org.bukkit.World here) { return new Location(here, x, y, z); }
        private double off(Location from) { return Math.hypot(Math.hypot(x + 0.5 - from.getX(), y + 0.5 - from.getY()), z + 0.5 - from.getZ()); }
    }
    private static Lost lost(Location at, BlockData was, long since) { return new Lost(at.getWorld().getUID(), at.getBlockX(), at.getBlockY(), at.getBlockZ(), was, since); }
    /** So many are remembered for each player, for so long; a blast is seen from so far; and so many are shown at once. */
    static final int REMEMBERED = 256, FORGOTTEN = 12_000, BLAST_SEEN = 32, SHOWN = 48;
    /** How big what is shown of a block is, and how far from it its holder may go before it is taken away. */
    static final double IMAGE = 0.5, LEAVES = 24;
    private final Map<UUID, ArrayDeque<Lost>> lost = new HashMap<>();
    /** The player broke that block. */
    public void broke(Player player, Location at, BlockData was) { if (server.solid(was)) lose(player, lost(at, was, now)); }
    private void lose(Player player, Lost block) {
        var known = lost.computeIfAbsent(player.getUniqueId(), first -> new ArrayDeque<>());
        known.addLast(block);
        while (known.size() > REMEMBERED) known.removeFirst();
    }
    /** A blast takes those blocks. Whoever is near knows what stood there. */
    public void blast(Location at, List<Block> blocks) {
        if (blocks.isEmpty()) return;
        var near = new ArrayList<Player>();
        for (Player player : server.players()) if (Objects.equals(player.getWorld(), at.getWorld()) && player.getLocation().distanceSquared(at) <= BLAST_SEEN * BLAST_SEEN) near.add(player);
        if (near.isEmpty()) return;
        for (Block block : blocks) {
            var was = block.getBlockData();
            if (!server.solid(was)) continue;
            var one = lost(block.getLocation(), was, now);
            for (Player player : near) lose(player, one);
        }
    }
    /** The blocks lost within so many blocks of the player where nothing stands now, the nearest first and no more than {@link #SHOWN}. */
    public List<Lost> lost(Player player, int wide) {
        var known = lost.get(player.getUniqueId());
        if (known == null) return List.of();
        while (!known.isEmpty() && now - known.getFirst().since >= FORGOTTEN) known.removeFirst();
        var here = player.getLocation();
        UUID world = here.getWorld().getUID();
        var places = new HashSet<Location>();
        var found = new ArrayList<Lost>();
        // The newest first: of two that stood in one place, the one that stood there last.
        for (var each = known.descendingIterator(); each.hasNext();) {
            var block = each.next();
            if (!block.world.equals(world) || block.off(here) > wide) continue;
            var at = block.at(here.getWorld());
            if (places.add(at) && server.open(at)) found.add(block);
        }
        found.sort(java.util.Comparator.comparingDouble(block -> block.off(here)));
        var shown = found.size() > SHOWN ? List.copyOf(found.subList(0, SHOWN)) : List.copyOf(found);
        return room(shown.size()) ? shown : List.of();
    }
    public boolean ruined(Player player) { return ruins.containsKey(player.getUniqueId()); }
    /** Small images of those blocks stand where they stood, for the player's eyes alone, until something stands there again. */
    public void ruins(Player player, List<Lost> blocks, long ticks) {
        if (ruined(player) || !player.isOnline() || player.isDead() || blocks.isEmpty()) return;
        double edge = (1 - IMAGE) / 2;
        var parts = new ArrayList<Part>();
        for (var block : blocks) parts.add(new Part(block.at(player.getWorld()), new Box(edge, edge, edge, IMAGE, IMAGE, IMAGE), block.was));
        var picture = new Picture(player, player.getLocation(), parts, now + ticks, LEAVES, Cue.RUINS_OVER, null);
        picture.seen.add(player);
        ruins.put(player.getUniqueId(), picture);
        server.cue(player, player.getLocation(), Cue.RUINS, player.getHeight());
    }
    /** Where something stands again the image goes. Whether none is left. */
    private boolean mended(Picture picture) {
        boolean left = picture.laid < picture.parts.size();
        for (int at = 0; at < picture.laid; at++) {
            var part = picture.parts.get(at);
            if (part.shown == null) continue;
            if (server.open(part.at)) { left = true; continue; }
            server.remove(part.shown);
            part.shown = null;
            server.cue(picture.player, part.at.clone().add(0.5, 0, 0.5), Cue.MENDED, 1);
        }
        return !left;
    }
}
