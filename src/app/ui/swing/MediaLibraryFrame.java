package app.ui.swing;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;

import app.catalog.ItemDescriptor;
import app.catalog.MediaCatalog;
import app.catalog.PropertyDefinition;
import app.domain.MediaItem;
import app.plugin.MediaPlugin;
import app.serialization.LibraryBsonSerializer;
import app.storage.MediaLibrary;

/**
 * Displays the main Swing window of the application.
 */
public final class MediaLibraryFrame extends JFrame {
    private final MediaCatalog catalog;
    private final MediaLibrary library;
    private final LibraryBsonSerializer serializer;
    private final List<MediaPlugin> plugins;
    private final ItemTableModel tableModel;
    private final JTable table;
    private final JTextArea detailsArea;
    private final JLabel statusLabel;

    private Path currentFile;

    /**
     * Creates the main application frame.
     *
     * @param catalog descriptor registry
     * @param library item storage
     * @param serializer BSON serializer
     * @param plugins loaded plugins
     */
    public MediaLibraryFrame(
            MediaCatalog catalog,
            MediaLibrary library,
            LibraryBsonSerializer serializer,
            List<MediaPlugin> plugins
    ) {
        this.catalog = catalog;
        this.library = library;
        this.serializer = serializer;
        this.plugins = List.copyOf(Objects.requireNonNull(plugins));
        this.tableModel = new ItemTableModel(catalog, library);
        this.table = new JTable(tableModel);
        this.detailsArea = new JTextArea();
        this.statusLabel = new JLabel("Ready.");

        buildWindow();
    }

    /**
     * Builds the window layout and event handlers.
     */
    private void buildWindow() {
        setTitle("Media Library Manager");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(980, 620));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(12, 12));
        setJMenuBar(createMenuBar());
        ((JPanel) getContentPane()).setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(createToolbar(), BorderLayout.NORTH);
        add(createContentSplit(), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        configureTable();
        configureDetailsArea();
        pack();
    }

    /**
     * Creates the main menu bar with plugin settings.
     *
     * @return configured menu bar
     */
    private JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        JMenu settingsMenu = new JMenu("Settings");
        JMenu pluginSettingsMenu = new JMenu("Plugin Settings");

        boolean hasConfigurablePlugins = false;
        for (MediaPlugin plugin : plugins) {
            if (!plugin.supportsSettings()) {
                continue;
            }

            JMenuItem pluginItem = new JMenuItem(plugin.pluginName());
            pluginItem.addActionListener(event -> plugin.openSettingsDialog(this));
            pluginSettingsMenu.add(pluginItem);
            hasConfigurablePlugins = true;
        }

        if (!hasConfigurablePlugins) {
            JMenuItem noSettingsItem = new JMenuItem("No configurable plugins loaded");
            noSettingsItem.setEnabled(false);
            pluginSettingsMenu.add(noSettingsItem);
        }

        settingsMenu.add(pluginSettingsMenu);
        menuBar.add(settingsMenu);
        return menuBar;
    }

    /**
     * Creates the top toolbar with all available actions.
     *
     * @return toolbar panel
     */
    private JPanel createToolbar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton addButton = new JButton("Add");
        addButton.addActionListener(event -> addItem());

        JButton editButton = new JButton("Edit");
        editButton.addActionListener(event -> editSelectedItem());

        JButton removeButton = new JButton("Remove");
        removeButton.addActionListener(event -> removeSelectedItem());

        JButton saveButton = new JButton("Save BSON");
        saveButton.addActionListener(event -> saveItems());

        JButton loadButton = new JButton("Load BSON");
        loadButton.addActionListener(event -> loadItems());

        panel.add(addButton);
        panel.add(editButton);
        panel.add(removeButton);
        panel.add(saveButton);
        panel.add(loadButton);
        return panel;
    }

    /**
     * Creates the main split pane with the table and details panel.
     *
     * @return content split pane
     */
    private JSplitPane createContentSplit() {
        JScrollPane tableScrollPane = new JScrollPane(table);
        tableScrollPane.setBorder(BorderFactory.createTitledBorder("Items"));

        JScrollPane detailsScrollPane = new JScrollPane(detailsArea);
        detailsScrollPane.setBorder(BorderFactory.createTitledBorder("Selected Item Details"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScrollPane, detailsScrollPane);
        splitPane.setResizeWeight(0.7);
        return splitPane;
    }

    /**
     * Configures selection handling and mouse interaction for the table.
     */
    private void configureTable() {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> updateDetailsArea());
        table.addMouseListener(new MouseAdapter() {
            /**
             * Opens the edit dialog when the user double-clicks one row.
             *
             * @param event mouse event
             */
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    editSelectedItem();
                }
            }
        });
    }

    /**
     * Configures the read-only details text area.
     */
    private void configureDetailsArea() {
        detailsArea.setEditable(false);
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);
    }

    /**
     * Opens the add-item dialog and appends the created item.
     */
    private void addItem() {
        MediaItem item = ItemDialog.showCreateDialog(this, catalog);
        if (item != null) {
            library.add(item);
            tableModel.refresh();
            selectRow(library.size() - 1);
            setStatus("Added " + catalog.descriptorOf(item).label() + ".");
        }
    }

    /**
     * Opens the edit dialog for the currently selected row.
     */
    private void editSelectedItem() {
        int index = selectedIndex();
        if (index < 0) {
            showMessage("Select an item first.");
            return;
        }

        MediaItem editedItem = ItemDialog.showEditDialog(this, catalog, library.get(index));
        if (editedItem != null) {
            library.set(index, editedItem);
            tableModel.refresh();
            selectRow(index);
            setStatus("Item updated.");
        }
    }

    /**
     * Removes the currently selected row after confirmation.
     */
    private void removeSelectedItem() {
        int index = selectedIndex();
        if (index < 0) {
            showMessage("Select an item first.");
            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Remove the selected item?",
                "Confirm Removal",
                JOptionPane.YES_NO_OPTION
        );
        if (choice == JOptionPane.YES_OPTION) {
            library.remove(index);
            tableModel.refresh();
            updateDetailsArea();
            setStatus("Item removed.");
        }
    }

    /**
     * Saves the current list into a BSON file chosen by the user.
     */
    private void saveItems() {
        Path path = chooseFile(true);
        if (path == null) {
            return;
        }

        try {
            serializer.save(path, library.items());
            currentFile = path;
            setStatus("Saved " + library.size() + " item(s) to " + path + ".");
        } catch (IOException | IllegalStateException exception) {
            showError("Save failed: " + exception.getMessage());
        }
    }

    /**
     * Loads a BSON file chosen by the user and replaces the current list.
     */
    private void loadItems() {
        Path path = chooseFile(false);
        if (path == null) {
            return;
        }

        try {
            library.replaceAll(serializer.load(path));
            currentFile = path;
            tableModel.refresh();
            updateDetailsArea();
            setStatus("Loaded " + library.size() + " item(s) from " + path + ".");
        } catch (IOException | IllegalStateException exception) {
            showError("Load failed: " + exception.getMessage());
        }
    }

    /**
     * Updates the details panel according to the selected row.
     */
    private void updateDetailsArea() {
        int index = selectedIndex();
        if (index < 0) {
            detailsArea.setText("No item selected.");
            return;
        }

        MediaItem item = library.get(index);
        ItemDescriptor descriptor = catalog.descriptorOf(item);
        StringJoiner joiner = new StringJoiner(System.lineSeparator());
        joiner.add("Type: " + descriptor.label());
        for (PropertyDefinition property : descriptor.properties()) {
            joiner.add(property.label() + ": " + property.format(item));
        }
        detailsArea.setText(joiner.toString());
        detailsArea.setCaretPosition(0);
    }

    /**
     * Shows a file chooser configured for BSON files.
     *
     * @param saveMode true for save mode, false for open mode
     * @return selected file path or null when cancelled
     */
    private Path chooseFile(boolean saveMode) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(saveMode ? "Save BSON File" : "Open BSON File");
        chooser.setFileFilter(new FileNameExtensionFilter("BSON files (*.bson)", "bson"));
        if (currentFile != null) {
            chooser.setSelectedFile(currentFile.toFile());
        }

        int result = saveMode ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        Path selectedPath = chooser.getSelectedFile().toPath();
        return saveMode ? ensureBsonExtension(selectedPath) : selectedPath;
    }

    /**
     * Appends the `.bson` extension when the user omitted it.
     *
     * @param path selected path
     * @return normalized BSON path
     */
    private Path ensureBsonExtension(Path path) {
        String fileName = path.getFileName().toString().toLowerCase();
        return fileName.endsWith(".bson") ? path : path.resolveSibling(path.getFileName() + ".bson");
    }

    /**
     * Returns the selected row index.
     *
     * @return selected row index or -1 when nothing is selected
     */
    private int selectedIndex() {
        return table.getSelectedRow();
    }

    /**
     * Selects one table row and updates the details panel.
     *
     * @param index row index
     */
    private void selectRow(int index) {
        if (index >= 0 && index < library.size()) {
            table.setRowSelectionInterval(index, index);
        }
        updateDetailsArea();
    }

    /**
     * Shows an informational message dialog.
     *
     * @param message message text
     */
    private void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message, "Media Library", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Shows an error dialog.
     *
     * @param message message text
     */
    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Updates the status bar at the bottom of the window.
     *
     * @param message new status message
     */
    private void setStatus(String message) {
        statusLabel.setText(message);
    }
}
