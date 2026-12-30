package com.byconity.assistant;

import com.byconity.assistant.data.ContentRepository;
import com.byconity.assistant.model.AppSettings;
import com.byconity.assistant.ui.MainController;
import com.byconity.assistant.util.SettingsStore;
import com.byconity.assistant.util.SingleInstance;
import com.byconity.assistant.util.TrayManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

/** JavaFX 应用入口。 */
public final class App extends Application {

    private SingleInstance singleInstance;
    private TrayManager tray;
    private AppSettings bootSettings;

    @Override
    public void init() {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> e.printStackTrace());
        try {
            bootSettings = SettingsStore.load();
        } catch (Exception e) {
            bootSettings = AppSettings.defaults();
        }
        singleInstance = SingleInstance.acquire(() -> {
            for (Stage s : Stage.getWindows().stream()
                    .filter(w -> w instanceof Stage).map(w -> (Stage) w).toList()) {
                if (!s.isShowing()) {
                    s.show();
                }
                s.toFront();
                s.setIconified(false);
                s.requestFocus();
            }
        });
        if (singleInstance == null) {
            Platform.exit();
        }
    }

    @Override
    public void start(Stage primaryStage) {
        if (singleInstance == null) {
            return;
        }
        try {
            AppSettings settings = bootSettings != null ? bootSettings : SettingsStore.load();
            ContentRepository repo = new ContentRepository();
            tray = new TrayManager();
            MainController controller = new MainController(primaryStage, settings, repo, tray);
            controller.build();
            tray.install(primaryStage, settings, controller::toggleWindow,
                    controller::setAlwaysOnTop, controller::exitApp);
            primaryStage.show();
            primaryStage.toFront();
        } catch (Exception e) {
            e.printStackTrace();
            Platform.exit();
        }
    }

    @Override
    public void stop() {
        if (tray != null) {
            tray.uninstall();
        }
        if (singleInstance != null) {
            singleInstance.release();
        }
    }
}
