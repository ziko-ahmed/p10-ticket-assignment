package io.prosperr.assignment.api;

import io.prosperr.assignment.domain.InvalidRequestException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

/** Enums travel as lowercase names in JSON, e.g. ROUND_ROBIN becomes "round_robin". */
final class WireNames {

    private WireNames() {}

    static String of(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    static <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
        for (E constant : type.getEnumConstants()) {
            if (of(constant).equals(value)) {
                return constant;
            }
        }
        throw new InvalidRequestException(
                "Unknown " + field + " '" + value + "'",
                Map.of("allowed", Arrays.stream(type.getEnumConstants()).map(WireNames::of).toList()));
    }
}
