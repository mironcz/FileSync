package cz.fsync;

import com.formdev.flatlaf.FlatLightLaf;
import cz.fsync.service.LocalFileService;
import cz.fsync.ui.MainWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class FileSyncApplication {
    private FileSyncApplication() {
    }

    public static void main(String[] args) {
        FlatLightLaf.setup();
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);

        SwingUtilities.invokeLater(() ->
                new MainWindow(new LocalFileService()).setVisible(true));
    }
}
