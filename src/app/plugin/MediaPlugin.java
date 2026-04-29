package app.plugin;

import java.awt.Component;

import app.catalog.MediaCatalog;
import app.serialization.bson.BsonDocument;

/**
 * Defines one dynamically loadable extension that can register new media item types
 * and optionally process BSON structures before save and after load.
 */
public interface MediaPlugin {

    /**
     * Returns the stable internal identifier of the plugin.
     *
     * @return plugin identifier
     */
    String pluginId();

    /**
     * Returns the user-facing plugin name.
     *
     * @return plugin name
     */
    String pluginName();

    /**
     * Registers all descriptors contributed by the plugin.
     *
     * @param builder temporary builder used for plugin registration
     */
    void register(MediaCatalog.Builder builder);

    /**
     * Applies a transformation before the root BSON document is written to disk.
     *
     * @param rootDocument mutable root BSON document
     */
    default void beforeSave(BsonDocument rootDocument) {
    }

    /**
     * Applies a transformation after the root BSON document is read from disk.
     *
     * @param rootDocument mutable root BSON document
     */
    default void afterLoad(BsonDocument rootDocument) {
    }

    /**
     * Returns the processing order for before-save and after-load hooks.
     * Lower values run first on save and last on load.
     *
     * @return plugin processing order
     */
    default int processingOrder() {
        return 100;
    }

    /**
     * Returns whether the plugin exposes configurable options in the settings menu.
     *
     * @return true when settings UI is available
     */
    default boolean supportsSettings() {
        return false;
    }

    /**
     * Opens the plugin-specific settings dialog.
     *
     * @param parent parent component for modal dialogs
     */
    default void openSettingsDialog(Component parent) {
    }
}
