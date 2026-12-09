package io.prosperr.assignment.api;

/** Every JSON endpoint. They are for machines (the main app, scripts) and all need the X-API-Key header. */
public final class ApiPaths {

    public static final String[] ALL = {
        "/assign", "/clients/**", "/agents/**", "/leaves/**", "/ticket-types/**", "/assignments/**", "/tickets/**",
        "/teams/**"
    };

    private ApiPaths() {}
}
