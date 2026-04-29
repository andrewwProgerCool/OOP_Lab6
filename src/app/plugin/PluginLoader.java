package app.plugin;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.stream.Stream;

import app.catalog.MediaCatalog;
import app.plugin.adapter.PluginAdapterFactory;
import app.plugin.legacy.LegacyMediaPlugin;

/**
 * Loads plugin JAR files from a folder and registers their descriptors.
 */
public final class PluginLoader {

    /**
     * Scans the plugin directory, loads every provider, and registers valid contributions.
     *
     * @param pluginsDirectory directory that contains plugin subdirectories or JAR files
     * @param builder base catalog builder
     * @return plugin loading report
     */
    public PluginLoadResult load(Path pluginsDirectory, MediaCatalog.Builder builder) {
        Objects.requireNonNull(pluginsDirectory, "pluginsDirectory must not be null.");
        Objects.requireNonNull(builder, "builder must not be null.");

        if (Files.notExists(pluginsDirectory)) {
            return new PluginLoadResult(List.of(), List.of(), List.of());
        }

        List<Path> jarFiles;
        try {
            jarFiles = findJarFiles(pluginsDirectory);
        } catch (IOException exception) {
            return new PluginLoadResult(
                    List.of(),
                    List.of(),
                    List.of("Cannot scan plugin directory '" + pluginsDirectory.toAbsolutePath() + "': "
                            + exception.getMessage())
            );
        }

        if (jarFiles.isEmpty()) {
            return new PluginLoadResult(List.of(), List.of(), List.of());
        }

        URLClassLoader classLoader = new URLClassLoader(toUrls(jarFiles), PluginLoader.class.getClassLoader());
        List<MediaPlugin> plugins = new ArrayList<>();
        List<String> loadedPlugins = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        loadProviders(classLoader, builder, plugins, loadedPlugins, errors);
        return new PluginLoadResult(plugins, loadedPlugins, errors);
    }

    /**
     * Finds all plugin JAR files below the configured plugin directory.
     *
     * @param pluginsDirectory root plugin directory
     * @return sorted plugin JAR list
     * @throws IOException when directory traversal fails
     */
    private static List<Path> findJarFiles(Path pluginsDirectory) throws IOException {
        try (Stream<Path> pathStream = Files.walk(pluginsDirectory)) {
            return pathStream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".jar"))
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
        }
    }

    /**
     * Converts all plugin paths to class-loader URLs.
     *
     * @param jarFiles plugin JAR files
     * @return URL array for the class loader
     */
    private static URL[] toUrls(List<Path> jarFiles) {
        URL[] urls = new URL[jarFiles.size()];
        for (int index = 0; index < jarFiles.size(); index++) {
            urls[index] = toUrl(jarFiles.get(index));
        }
        return urls;
    }

    /**
     * Converts one plugin path to a loadable URL.
     *
     * @param jarFile plugin JAR file
     * @return plugin URL
     */
    private static URL toUrl(Path jarFile) {
        try {
            return jarFile.toUri().toURL();
        } catch (IOException exception) {
            throw new IllegalArgumentException("Cannot convert plugin path to URL: " + jarFile, exception);
        }
    }

    /**
     * Instantiates all discovered providers and merges their descriptors into the base catalog.
     *
     * @param classLoader plugin class loader
     * @param builder base catalog builder
     * @param loadedPlugins collected success messages
     * @param errors collected error messages
     */
    private static void loadProviders(
            URLClassLoader classLoader,
            MediaCatalog.Builder builder,
            List<MediaPlugin> plugins,
            List<String> loadedPlugins,
            List<String> errors
    ) {
        PluginAdapterFactory adapterFactory = new PluginAdapterFactory();
        boolean hasProviders = false;
        hasProviders |= loadModernProviders(classLoader, builder, plugins, loadedPlugins, errors);
        hasProviders |= loadLegacyProviders(classLoader, builder, plugins, loadedPlugins, errors, adapterFactory);

        if (!hasProviders && errors.isEmpty()) {
            errors.add("No valid plugin providers were found in the plugin directory.");
        }
    }

    /**
     * Loads plugins that already implement the current {@link MediaPlugin} contract.
     *
     * @param classLoader plugin class loader
     * @param builder base catalog builder
     * @param plugins loaded plugin list
     * @param loadedPlugins loaded plugin names
     * @param errors collected error messages
     * @return true when at least one provider entry was discovered
     */
    private static boolean loadModernProviders(
            URLClassLoader classLoader,
            MediaCatalog.Builder builder,
            List<MediaPlugin> plugins,
            List<String> loadedPlugins,
            List<String> errors
    ) {
        List<ServiceLoader.Provider<MediaPlugin>> providers;
        try {
            providers = ServiceLoader.load(MediaPlugin.class, classLoader).stream().toList();
        } catch (ServiceConfigurationError error) {
            errors.add("Cannot inspect MediaPlugin providers: " + error.getMessage());
            return false;
        }

        for (ServiceLoader.Provider<MediaPlugin> provider : providers) {
            try {
                registerPlugin(provider.get(), builder, plugins, loadedPlugins);
            } catch (ServiceConfigurationError | RuntimeException exception) {
                errors.add("Failed to load plugin '" + safeProviderName(provider) + "': " + exception.getMessage());
            }
        }
        return !providers.isEmpty();
    }

    /**
     * Loads legacy plugin providers and adapts them to the current plugin API.
     *
     * @param classLoader plugin class loader
     * @param builder base catalog builder
     * @param plugins loaded plugin list
     * @param loadedPlugins loaded plugin names
     * @param errors collected error messages
     * @param adapterFactory adapter factory for legacy plugins
     * @return true when at least one provider entry was discovered
     */
    private static boolean loadLegacyProviders(
            URLClassLoader classLoader,
            MediaCatalog.Builder builder,
            List<MediaPlugin> plugins,
            List<String> loadedPlugins,
            List<String> errors,
            PluginAdapterFactory adapterFactory
    ) {
        List<ServiceLoader.Provider<LegacyMediaPlugin>> providers;
        try {
            providers = ServiceLoader.load(LegacyMediaPlugin.class, classLoader).stream().toList();
        } catch (ServiceConfigurationError error) {
            errors.add("Cannot inspect legacy plugin providers: " + error.getMessage());
            return false;
        }

        for (ServiceLoader.Provider<LegacyMediaPlugin> provider : providers) {
            try {
                MediaPlugin adaptedPlugin = adapterFactory.adaptLegacy(provider.get());
                registerPlugin(adaptedPlugin, builder, plugins, loadedPlugins);
            } catch (ServiceConfigurationError | RuntimeException exception) {
                errors.add("Failed to adapt legacy plugin '" + safeProviderName(provider) + "': "
                        + exception.getMessage());
            }
        }
        return !providers.isEmpty();
    }

    /**
     * Registers one plugin and appends the summary entry.
     *
     * @param plugin plugin instance
     * @param builder base catalog builder
     * @param plugins loaded plugin list
     * @param loadedPlugins loaded plugin names
     */
    private static void registerPlugin(
            MediaPlugin plugin,
            MediaCatalog.Builder builder,
            List<MediaPlugin> plugins,
            List<String> loadedPlugins
    ) {
        MediaCatalog.Builder pluginBuilder = MediaCatalog.builder();
        plugin.register(pluginBuilder);
        builder.addDescriptors(pluginBuilder.build().descriptors());
        plugins.add(plugin);
        loadedPlugins.add(plugin.pluginName() + " [" + plugin.pluginId() + "]");
    }

    /**
     * Extracts the provider class name without interrupting error handling.
     *
     * @param provider service provider descriptor
     * @return provider class name or a generic placeholder
     */
    private static <T> String safeProviderName(ServiceLoader.Provider<T> provider) {
        try {
            return provider.type().getName();
        } catch (ServiceConfigurationError error) {
            return "unknown-provider";
        }
    }
}
