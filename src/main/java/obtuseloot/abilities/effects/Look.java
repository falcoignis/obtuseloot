package obtuseloot.abilities.effects;

/**
 * What stands in the blocks around one spot, read once and only as far as somebody asked. A sense asks for the nearest
 * of many kinds of thing, and several items answer the same moment; without this each of them would read the same
 * blocks again, and a longer sense would cost the server more.
 */
final class Look<T> {
    /** What a block is made of, or null where nothing can be read: outside the world or in a chunk that is not loaded. */
    interface Reader<T> { T at(int x, int y, int z); }

    private final int x, y, z, most, side;
    private final Reader<T> reader;
    private final Object[] seen;
    private int reach = -1;

    Look(int x, int y, int z, int most, Reader<T> reader) {
        this.x = x; this.y = y; this.z = z; this.most = most; this.side = 2 * most + 1; this.reader = reader;
        this.seen = new Object[side * side * side];
    }

    /** Reads what has not been read yet, out to that many blocks on every side. */
    Look<T> widen(int range) {
        if (range > most) throw new IllegalArgumentException("Further than this look can reach");
        for (int dx = -range; dx <= range; dx++) for (int dz = -range; dz <= range; dz++) for (int dy = -range; dy <= range; dy++)
            if (Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) > reach) seen[index(dx, dy, dz)] = reader.at(x + dx, y + dy, z + dz);
        reach = Math.max(reach, range);
        return this;
    }

    /** What was read at that block; the block must lie within what {@link #widen} has read. */
    @SuppressWarnings("unchecked") T at(int bx, int by, int bz) {
        int dx = bx - x, dy = by - y, dz = bz - z;
        if (Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) > reach) throw new IllegalArgumentException("Not read");
        return (T) seen[index(dx, dy, dz)];
    }
    private int index(int dx, int dy, int dz) { return ((dx + most) * side + dz + most) * side + dy + most; }

    /** The looks of one moment: whoever asks about the same spot at the same moment gets the same look. */
    static final class Shared<K, T> {
        private final java.util.Map<K, Look<T>> kept = new java.util.HashMap<>();
        private final int most;
        private long moment = Long.MIN_VALUE;
        /** A look holds some thousand blocks, so only {@code most} are kept; whoever asks about a further spot reads for themselves. */
        Shared(int most) { this.most = most; }
        Look<T> at(long now, K spot, java.util.function.Supplier<Look<T>> fresh) {
            if (now != moment) { kept.clear(); moment = now; }
            var look = kept.get(spot);
            if (look == null) {
                look = fresh.get();
                if (kept.size() < most) kept.put(spot, look);
            }
            return look;
        }
    }
}
