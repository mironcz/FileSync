package cz.fsync.ui;

import cz.fsync.model.LocalFileEntry;
import cz.fsync.service.LocalFileService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class MainWindow extends JFrame {
    private static final Color MUTED = new Color(105, 117, 134);
    private static final DateTimeFormatter MODIFIED_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final LocalFileService localFileService;
    private final FileTableModel localModel = new FileTableModel();
    private Path localDirectory = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();
    private JTextField localPathField;
    private JLabel localStatus;
    private JLabel statusBar;

    public MainWindow(LocalFileService localFileService) {
        super("FileSync");
        this.localFileService = localFileService;
        initialize();
    }

    private void initialize() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 560));
        setSize(1180, 760);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        add(createToolbar(), BorderLayout.NORTH);

        JPanel localPane = createLocalPane(createFileTable(localModel));
        JPanel remotePane = createRemotePane();
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, localPane, remotePane);
        splitPane.setResizeWeight(0.5);
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        splitPane.setDividerSize(7);
        add(splitPane, BorderLayout.CENTER);

        statusBar = new JLabel("Готово");
        statusBar.setBorder(new EmptyBorder(8, 16, 8, 16));
        statusBar.setForeground(MUTED);
        add(statusBar, BorderLayout.SOUTH);

        loadLocalDirectory();
    }

    private JPanel createToolbar() {
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setBorder(new EmptyBorder(12, 16, 12, 16));

        JLabel brand = new JLabel("FileSync");
        brand.setFont(brand.getFont().deriveFont(Font.BOLD, 20f));
        toolbar.add(brand, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton chooseFolder = new JButton("Выбрать папку");
        chooseFolder.addActionListener(event -> chooseLocalDirectory());

        JButton refresh = new JButton("Обновить");
        refresh.addActionListener(event -> loadLocalDirectory());

        JButton connect = new JButton("Подключиться");
        connect.addActionListener(event -> showConnectionNotice());

        JButton synchronize = new JButton("Синхронизировать");
        synchronize.setEnabled(false);
        synchronize.setToolTipText("Синхронизация появится в следующей версии");

        actions.add(chooseFolder);
        actions.add(refresh);
        actions.add(connect);
        actions.add(synchronize);
        toolbar.add(actions, BorderLayout.EAST);
        return toolbar;
    }

    private JPanel createLocalPane(JTable table) {
        JPanel pane = createPaneShell();
        pane.add(createPaneHeading("Локальные файлы", "Этот компьютер"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(new EmptyBorder(0, 12, 12, 12));
        JPanel pathBar = new JPanel(new BorderLayout(8, 0));

        JButton up = new JButton("↑");
        up.setToolTipText("На уровень выше");
        up.setPreferredSize(new Dimension(38, 32));
        up.addActionListener(event -> {
            Path parent = localDirectory.getParent();
            if (parent != null) {
                localDirectory = parent;
                loadLocalDirectory();
            }
        });

        localPathField = new JTextField();
        localPathField.setEditable(false);
        pathBar.add(up, BorderLayout.WEST);
        pathBar.add(localPathField, BorderLayout.CENTER);

        localStatus = new JLabel(" ");
        localStatus.setForeground(MUTED);
        localStatus.setBorder(new EmptyBorder(2, 2, 0, 2));
        JPanel tableArea = new JPanel(new BorderLayout(0, 6));
        tableArea.add(pathBar, BorderLayout.NORTH);
        tableArea.add(new JScrollPane(table), BorderLayout.CENTER);
        tableArea.add(localStatus, BorderLayout.SOUTH);
        content.add(tableArea, BorderLayout.CENTER);
        pane.add(content, BorderLayout.CENTER);

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    int modelRow = table.convertRowIndexToModel(table.getSelectedRow());
                    LocalFileEntry selected = localModel.entryAt(modelRow);
                    if (selected.directory()) {
                        localDirectory = selected.path();
                        loadLocalDirectory();
                    }
                }
            }
        });
        return pane;
    }

    private JPanel createRemotePane() {
        JPanel pane = createPaneShell();
        pane.add(createPaneHeading("Файлы сервера", "SSH / SFTP"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBorder(new EmptyBorder(0, 12, 12, 12));
        JTextField remotePath = new JTextField("/");
        remotePath.setEditable(false);
        content.add(remotePath, BorderLayout.NORTH);

        JLabel placeholder = new JLabel(
                "<html><div style='text-align:center'>"
                        + "<b>Сервер не подключён</b><br><br>"
                        + "После подключения здесь появятся<br>файлы и папки сервера."
                        + "</div></html>",
                SwingConstants.CENTER);
        placeholder.setForeground(MUTED);
        placeholder.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(224, 229, 236)),
                new EmptyBorder(20, 20, 20, 20)));
        content.add(placeholder, BorderLayout.CENTER);
        pane.add(content, BorderLayout.CENTER);
        return pane;
    }

    private JPanel createPaneShell() {
        JPanel pane = new JPanel(new BorderLayout());
        pane.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(224, 229, 236)));
        return pane;
    }

    private JPanel createPaneHeading(String title, String subtitle) {
        JPanel heading = new JPanel(new GridLayout(2, 1, 0, 3));
        heading.setBorder(new EmptyBorder(14, 14, 12, 14));
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 15f));
        JLabel subtitleLabel = new JLabel(subtitle);
        subtitleLabel.setForeground(MUTED);
        heading.add(titleLabel);
        heading.add(subtitleLabel);
        return heading;
    }

    private JTable createFileTable(FileTableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(30);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setBorder(BorderFactory.createEmptyBorder());

        TableColumnModel columns = table.getColumnModel();
        columns.getColumn(0).setPreferredWidth(230);
        columns.getColumn(1).setPreferredWidth(75);
        columns.getColumn(2).setPreferredWidth(85);
        columns.getColumn(3).setPreferredWidth(125);
        DefaultTableCellRenderer rightAligned = new DefaultTableCellRenderer();
        rightAligned.setHorizontalAlignment(SwingConstants.RIGHT);
        columns.getColumn(2).setCellRenderer(rightAligned);
        return table;
    }

    private void chooseLocalDirectory() {
        JFileChooser chooser = new JFileChooser(localDirectory.toFile());
        chooser.setDialogTitle("Выберите локальную папку");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            localDirectory = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
            loadLocalDirectory();
        }
    }

    private void loadLocalDirectory() {
        try {
            List<LocalFileEntry> entries = localFileService.listDirectory(localDirectory);
            localModel.setEntries(entries);
            localStatus.setText(entries.size() + " объектов");
            statusBar.setText("Локальная папка загружена · " + entries.size() + " объектов");
        } catch (IOException | SecurityException exception) {
            showLocalDirectoryError(exception);
        } finally {
            localPathField.setText(localDirectory.toString());
        }
    }

    private void showLocalDirectoryError(Exception exception) {
        localModel.setEntries(List.of());
        localStatus.setText("0 объектов");
        statusBar.setText("Не удалось прочитать локальную папку");
        JOptionPane.showMessageDialog(this,
                "Не удалось прочитать папку:\n" + exception.getMessage(),
                "Ошибка чтения", JOptionPane.ERROR_MESSAGE);
    }

    private void showConnectionNotice() {
        JOptionPane.showMessageDialog(this,
                "Подключение по SSH будет добавлено в следующем этапе разработки.\n"
                        + "Сейчас серверная панель показана как макет.",
                "Подключение к серверу", JOptionPane.INFORMATION_MESSAGE);
    }

    private static String displayType(LocalFileEntry entry) {
        if (entry.directory()) {
            return "Папка";
        }
        String fileName = entry.name();
        int dot = fileName.lastIndexOf('.');
        return dot > 0 && dot < fileName.length() - 1
                ? fileName.substring(dot + 1).toUpperCase(Locale.ROOT) + " файл"
                : "Файл";
    }

    private static String displaySize(LocalFileEntry entry) {
        if (entry.directory()) {
            return "";
        }
        long bytes = entry.sizeBytes();
        if (bytes < 1024) {
            return bytes + " Б";
        }
        String[] units = {"КБ", "МБ", "ГБ", "ТБ"};
        double size = bytes;
        int unit = -1;
        do {
            size /= 1024;
            unit++;
        } while (size >= 1024 && unit < units.length - 1);
        return String.format(Locale.forLanguageTag("ru-RU"), "%.1f %s", size, units[unit]);
    }

    private static final class FileTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Имя", "Тип", "Размер", "Изменён"};
        private List<LocalFileEntry> entries = List.of();

        private void setEntries(List<LocalFileEntry> entries) {
            this.entries = List.copyOf(entries);
            fireTableDataChanged();
        }

        private LocalFileEntry entryAt(int row) {
            return entries.get(row);
        }

        @Override
        public int getRowCount() {
            return entries.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int row, int column) {
            LocalFileEntry entry = entries.get(row);
            return switch (column) {
                case 0 -> entry.name();
                case 1 -> displayType(entry);
                case 2 -> displaySize(entry);
                case 3 -> MODIFIED_FORMAT.format(entry.lastModified());
                default -> throw new IndexOutOfBoundsException("Unknown column: " + column);
            };
        }
    }
}
