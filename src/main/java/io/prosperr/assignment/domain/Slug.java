package io.prosperr.assignment.domain;

/** The short readable IDs supervisors choose for clients, agents and ticket types: "acme", "asha", "refund". */
public final class Slug {

    public static final String PATTERN = "[a-z0-9][a-z0-9-]{0,39}";

    private Slug() {}

    public static String require(String id, String what) {
        if (id == null || !id.matches(PATTERN)) {
            throw new InvalidRequestException(
                    what + " ID '" + id + "' must be lowercase letters, digits and dashes, like 'acme'");
        }
        return id;
    }
}
