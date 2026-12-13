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

    /** A player said something in chat. Runs on the server thread. */
    default void onChat(String player, String message) {}

    /** A command was executed (already allowed, not yet run). Runs on the server thread. */
    default void onCommand(String sender, String command) {}

    /** Called before the module is unloaded or replaced by a new version. */
    default void dispose() {}

    /**
     * Optional sidebar entry. Return null to stay API-only.
     *
     * <p>Icons: return the resource path of a 64x64 PNG inside the jar (e.g. {@code "icon.png"}),
     * or a single SVG path string starting with {@code "<svg"} using a 24x24 viewBox and
     * {@code stroke="currentColor"}. PNG is preferred; both are rendered at 20x20 in the sidebar.
     */
    default NavPage page() {
        return null;
    }

    /** A sidebar contribution: id is used in the URL, icon per the rule in {@link #page()}. */
    final class NavPage {

        public final String id;
        public final String label;
        public final String icon;

        public NavPage(String id, String label, String icon) {
            this.id = id;
            this.label = label;
            this.icon = icon;
        }
    }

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

        /**
         * Registers a JSON handler at /api/ext/&lt;id&gt;/&lt;path&gt;.
         *
         * <p>A path ending with {@code /} acts as a prefix: it also receives deeper URLs, so
         * {@code route("files/", h)} serves {@code files/a/b}.
         */
        void route(String path, RouteHandler handler);

        /** Persistent per-module storage, loaded lazily from disk. */
        Store store();
    }

    /** Minimal handler contract: return a JSON string, or null for 404. */
    interface RouteHandler {

        /** @param body request body, already decoded as UTF-8 (empty string when none) */
        String handle(String method, String query, String body) throws Exception;
    }

    /** Tiny persistent key-value store living in the module's data directory. */
    interface Store {

        String get(String key, String def);

        void put(String key, String value);

        /** Writes pending changes to disk. */
        void save();
    }
}
