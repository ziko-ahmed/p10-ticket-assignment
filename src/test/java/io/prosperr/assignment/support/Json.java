package io.prosperr.assignment.support;

import java.util.List;
import java.util.StringJoiner;
import java.util.stream.Collectors;

final class Json {

    private Json() {}

    static String object(Object... keysAndValues) {
        StringJoiner json = new StringJoiner(",", "{", "}");
        for (int i = 0; i < keysAndValues.length; i += 2) {
            json.add(quote(keysAndValues[i].toString()) + ":" + value(keysAndValues[i + 1]));
        }
        return json.toString();
    }

    private static String value(Object value) {
        return switch (value) {
            case null -> "null";
            case Number number -> number.toString();
            case Boolean bool -> bool.toString();
            case List<?> list -> list.stream().map(Json::value).collect(Collectors.joining(",", "[", "]"));
            default -> quote(value.toString());
        };
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
