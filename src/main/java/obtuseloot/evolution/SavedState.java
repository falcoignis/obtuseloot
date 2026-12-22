package obtuseloot.evolution;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Strict reads of saved values: a wrong or missing one throws, so damaged state is never mistaken for an empty start. */
public final class SavedState {
    private SavedState() {
    }

    public static int count(Map<?, ?> state, String key) {
        int value = windowOrNone(state, key);
        if (value < 0) {
            throw invalid(key);
        }
        return value;
    }

    /** A window number, or -1 for "never". */
    public static int windowOrNone(Map<?, ?> state, String key) {
        if (state.get(key) instanceof Integer value && value >= -1) {
            return value;
        }
        throw invalid(key);
    }

    public static double number(Map<?, ?> state, String key) {
        return finite(state.get(key), key);
    }

    public static boolean flag(Map<?, ?> state, String key) {
        if (state.get(key) instanceof Boolean value) {
            return value;
        }
        throw invalid(key);
    }

    public static String text(Map<?, ?> state, String key) {
        if (state.get(key) instanceof String value && !value.isBlank()) {
            return value;
        }
        throw invalid(key);
    }

    public static Map<?, ?> map(Map<?, ?> state, String key) {
        if (state.get(key) instanceof Map<?, ?> value) {
            return value;
        }
        throw invalid(key);
    }

    public static List<Map<?, ?>> rows(Map<?, ?> state, String key) {
        List<Map<?, ?>> rows = new ArrayList<>();
        for (Object row : list(state, key)) {
            if (!(row instanceof Map<?, ?> map)) {
                throw invalid(key);
            }
            rows.add(map);
        }
        return rows;
    }

    public static List<Double> numbers(Map<?, ?> state, String key) {
        List<Double> numbers = new ArrayList<>();
        for (Object value : list(state, key)) {
            numbers.add(finite(value, key));
        }
        return numbers;
    }

    public static List<?> list(Map<?, ?> state, String key) {
        if (state.get(key) instanceof List<?> value) {
            return value;
        }
        throw invalid(key);
    }

    private static double finite(Object value, String key) {
        if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
            return number.doubleValue();
        }
        throw invalid(key);
    }

    private static IllegalArgumentException invalid(String key) {
        return new IllegalArgumentException("Missing or invalid saved value: " + key);
    }
}
