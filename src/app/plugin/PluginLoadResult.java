package app.plugin;

import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

/**
 * Stores the outcome of one plugin loading session.
 */
public final class PluginLoadResult {
    private final List<MediaPlugin> plugins;
    private final List<String> loadedPlugins;
    private final List<String> errors;

    /**
     * Creates an immutable plugin loading report.
     *
     * @param plugins successfully loaded plugin instances
     * @param loadedPlugins successfully loaded plugin names
     * @param errors plugin loading errors
     */
    public PluginLoadResult(List<MediaPlugin> plugins, List<String> loadedPlugins, List<String> errors) {
        this.plugins = List.copyOf(Objects.requireNonNull(plugins));
        this.loadedPlugins = List.copyOf(Objects.requireNonNull(loadedPlugins));
        this.errors = List.copyOf(Objects.requireNonNull(errors));
    }

    /**
     * Returns loaded plugin instances.
     *
     * @return loaded plugin instances
     */
    public List<MediaPlugin> plugins() {
        return plugins;
    }

    /**
     * Returns the successfully loaded plugins.
     *
     * @return loaded plugin names
     */
    public List<String> loadedPlugins() {
        return loadedPlugins;
    }

    /**
     * Returns all plugin loading errors.
     *
     * @return error messages
     */
    public List<String> errors() {
        return errors;
    }

    /**
     * Returns whether the loader produced any warnings or errors.
     *
     * @return true when at least one error exists
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /**
     * Returns whether there is nothing to report to the user.
     *
     * @return true when both lists are empty
     */
    public boolean isEmpty() {
        return loadedPlugins.isEmpty() && errors.isEmpty();
    }

    /**
     * Builds a human-readable summary of loaded plugins and rejected ones.
     *
     * @return formatted report text
     */
    public String summary() {
        StringJoiner joiner = new StringJoiner(System.lineSeparator());
        if (!loadedPlugins.isEmpty()) {
            joiner.add("Loaded plugins:");
            for (String pluginName : loadedPlugins) {
                joiner.add("- " + pluginName);
            }
        }

        if (!errors.isEmpty()) {
            if (!loadedPlugins.isEmpty()) {
                joiner.add("");
            }
            joiner.add("Plugin loading errors:");
            for (String error : errors) {
                joiner.add("- " + error);
            }
        }
        return joiner.toString();
    }
}
