package app;

import java.nio.file.Path;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import app.catalog.MediaCatalog;
import app.plugin.PluginLoadResult;
import app.plugin.PluginLoader;
import app.serialization.LibraryBsonSerializer;
import app.storage.MediaLibrary;
import app.ui.swing.MediaLibraryFrame;

/**
 * Starts the Swing application and loads dynamic plugins.
 */
public final class Main {
    private static final Path PLUGINS_DIRECTORY = Path.of("plugins");

    /**
     * Launches the media library program.
     *
     * @param args command-line arguments that are not used by this program
     */
    public static void main(String[] args) {
        configureLookAndFeel();
        SwingUtilities.invokeLater(Main::showMainWindow);
    }

    /**
     * Applies the system look and feel when it is available.
     */
    private static void configureLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    /**
     * Creates dependencies, loads plugins, and opens the main frame.
     */
    private static void showMainWindow() {
        MediaCatalog.Builder catalogBuilder = MediaCatalog.builder();
        MediaCatalog.registerDefaultDescriptors(catalogBuilder);

        PluginLoader pluginLoader = new PluginLoader();
        PluginLoadResult pluginLoadResult = pluginLoader.load(PLUGINS_DIRECTORY, catalogBuilder);

        MediaCatalog catalog = catalogBuilder.build();
        MediaLibrary library = new MediaLibrary();
        LibraryBsonSerializer serializer = new LibraryBsonSerializer(catalog, pluginLoadResult.plugins());
        MediaLibraryFrame frame = new MediaLibraryFrame(catalog, library, serializer, pluginLoadResult.plugins());
        frame.setVisible(true);
        showPluginLoadSummary(frame, pluginLoadResult);
    }

    /**
     * Displays a short startup report when plugins were loaded or rejected.
     *
     * @param frame main application frame
     * @param pluginLoadResult plugin loading summary
     */
    private static void showPluginLoadSummary(MediaLibraryFrame frame, PluginLoadResult pluginLoadResult) {
        if (pluginLoadResult.isEmpty()) {
            return;
        }

        JOptionPane.showMessageDialog(
                frame,
                pluginLoadResult.summary(),
                pluginLoadResult.hasErrors() ? "Plugins Loaded With Warnings" : "Plugins Loaded",
                pluginLoadResult.hasErrors() ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE
        );
    }
}
