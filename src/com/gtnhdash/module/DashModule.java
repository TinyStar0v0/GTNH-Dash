package com.gtnhdash.module;

import java.io.File;

/**
 * A dashboard module. Put a compiled jar into {@code config/gtnhdash-modules/} with a
 * {@code module.json} entry ({@code {"id":"my-module","main":"com.example.MyModule"}}) and the
 * panel will load it, no restart needed.
 */
public interface DashModule {

    /** Unique id, lower case, used in the URL: /api/ext/&lt;id&gt;/... */
    String id();

    /** Human readable name for the settings page. */
    String name();

    /** Called once when the module is loaded or reloaded. */
    void init(ModuleContext ctx) throws Exception;

    /** Called every module tick (once per second, on the server thread). */
    default void tick() {}

    /** Called before the module is unloaded or replaced by a new version. */
    default void dispose() {}

    /** A short status line shown in the settings page. */
    default String status() {
        return "";
    }

    /** Provided to the module by the host. */
    interface ModuleContext {

        /** Directory the module can use for its own files (created on demand). */
        File dataDirectory();

        /** How often the host ticks modules, in milliseconds. */
        long tickIntervalMs();

        /** True when the panel may change state (security.allowControl). */
        boolean allowControl();

        /** Writes a line to the panel log. */
        void log(String message);

        /** Registers a JSON GET/POST handler at /api/ext/&lt;id&gt;/&lt;path&gt;. */
        void route(String path, RouteHandler handler);
    }

    /** Minimal handler contract: return a JSON string, or null for 404. */
    interface RouteHandler {

        String handle(String method, String query) throws Exception;
    }
}
