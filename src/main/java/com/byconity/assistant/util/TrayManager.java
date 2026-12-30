package com.byconity.assistant.util;

import com.byconity.assistant.model.AppSettings;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.awt.AWTException;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/**
 * 系统托盘：支持置顶开关、退出（双击托盘图标恢复主窗口）。
 * <p>
 * 托盘菜单使用 JavaFX 自绘（与主界面同一套 {@code app.css} 与主题），
 * 不再使用 AWT {@code PopupMenu}：Windows 原生菜单不受 Java 字体配置控制，
 * 在部分系统字体（如 Segoe UI）下中文会显示为方块乱码。
 * 若系统托盘不可用（如无托盘区域），静默降级，不影响主功能。
 */
public final class TrayManager {

    private TrayIcon trayIcon;
    private Stage popup;
    private Button pinItem;
    private AppSettings settings;
    private Runnable onToggle;
    private Consumer<Boolean> onPinChanged;
    private Runnable onExit;

    public boolean install(Stage stage, AppSettings settings, Runnable onToggle,
                           Consumer<Boolean> onPinChanged, Runnable onExit) {
        if (trayIcon != null) {
            return true;
        }
        if (!SystemTray.isSupported()) {
            return false;
        }
        this.settings = settings;
        this.onToggle = onToggle;
        this.onPinChanged = onPinChanged;
        this.onExit = onExit;
        try {
            trayIcon = new TrayIcon(IconFactory.trayImage(), "ByConity辅助");
            trayIcon.setImageAutoSize(true);
            trayIcon.addActionListener(e -> Platform.runLater(onToggle));
            trayIcon.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseReleased(MouseEvent e) {
                    if (e.isPopupTrigger()) {
                        showPopupMenu();
                    }
                }
            });
            SystemTray.getSystemTray().add(trayIcon);
            return true;
        } catch (AWTException | IllegalStateException e) {
            return false;
        }
    }

    /** 显示托盘右键菜单（若已显示则收起）。 */
    public void showPopupMenu() {
        Platform.runLater(() -> {
            boolean wasShowing = popup != null && popup.isShowing();
            hidePopup();
            if (!wasShowing) {
                showPopup();
            }
        });
    }

    private void showPopup() {
        if (settings == null) {
            return;
        }
        boolean dark = AppSettings.THEME_DARK.equals(settings.theme);
        Stage menu = new Stage(StageStyle.TRANSPARENT);
        menu.setTitle("ByConity辅助");
        menu.setAlwaysOnTop(true);
        menu.setResizable(false);
        IconFactory.applyTo(menu);

        StackPane root = new StackPane();
        root.getStyleClass().addAll("glass-panel", "tray-menu", dark ? "theme-dark" : "theme-light");
        root.setPadding(new Insets(6));
        String rgb = dark ? "30,39,56" : "255,255,255";
        root.setStyle("-fx-background-color: rgba(" + rgb + "," +
                String.format("%.3f", settings.backgroundOpacity) +
                "); -fx-font-size: " + settings.fontSize + "px;");

        boolean pinned = settings.alwaysOnTop;
        pinItem = trayItem(pinned ? "✓ 始终置顶" : "始终置顶");
        pinItem.setOnAction(e -> {
            hidePopup();
            boolean next = !settings.alwaysOnTop;
            Platform.runLater(() -> {
                onPinChanged.accept(next);
                updatePinLabel(next);
            });
        });
        Region sep = new Region();
        sep.getStyleClass().add("tray-menu-sep");
        VBox.setMargin(sep, new Insets(3, 8, 3, 8));
        Button exit = trayItem("退出");
        exit.setOnAction(e -> {
            hidePopup();
            Platform.runLater(onExit);
        });

        VBox list = new VBox(2, pinItem, sep, exit);
        list.getStyleClass().add("tray-menu-list");
        root.getChildren().add(list);

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().add("/css/app.css");
        scene.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                hidePopup();
            }
        });
        menu.setScene(scene);
        menu.sizeToScene();

        // 贴近鼠标指针显示（托盘通常在屏幕右下角，默认在指针左上方展开），并夹取到屏幕可视区域
        Point pointer = MouseInfo.getPointerInfo() != null
                ? MouseInfo.getPointerInfo().getLocation() : new Point(0, 0);
        double w = menu.getWidth() > 0 ? menu.getWidth() : 184;
        double h = menu.getHeight() > 0 ? menu.getHeight() : 140;
        Rectangle2D vb = screenBoundsFor(pointer.x, pointer.y);
        double x = pointer.x - w + 4;
        double y = pointer.y - h - 6;
        if (y < vb.getMinY() + 4) {
            y = pointer.y + 6;
        }
        x = Math.max(vb.getMinX() + 4, Math.min(x, vb.getMaxX() - w - 4));
        y = Math.max(vb.getMinY() + 4, Math.min(y, vb.getMaxY() - h - 4));
        menu.setX(x);
        menu.setY(y);

        popup = menu;
        menu.setOnHidden(e -> {
            if (popup == menu) {
                popup = null;
                pinItem = null;
            }
        });
        menu.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                hidePopup();
            }
        });
        menu.show();
        menu.toFront();
        menu.requestFocus();
    }

    private static Button trayItem(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("tray-menu-item");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setAlignment(Pos.CENTER_LEFT);
        // 不自动抢占焦点，避免刚弹出时第一项就处于高亮态（悬停仍会高亮）
        b.setFocusTraversable(false);
        return b;
    }

    private static Rectangle2D screenBoundsFor(double x, double y) {
        for (Screen s : Screen.getScreens()) {
            if (s.getVisualBounds().contains(x, y)) {
                return s.getVisualBounds();
            }
        }
        return Screen.getPrimary().getVisualBounds();
    }

    private void hidePopup() {
        Stage p = popup;
        popup = null;
        pinItem = null;
        if (p != null) {
            p.hide();
        }
    }

    public void updatePinLabel(boolean pinned) {
        if (pinItem != null) {
            pinItem.setText(pinned ? "✓ 始终置顶" : "始终置顶");
        }
    }

    public void showMessage(String caption, String text) {
        if (trayIcon != null) {
            trayIcon.displayMessage(caption, text, TrayIcon.MessageType.INFO);
        }
    }

    public void uninstall() {
        hidePopup();
        if (trayIcon != null) {
            try {
                SystemTray.getSystemTray().remove(trayIcon);
            } catch (Exception ignored) {
                // ignore
            }
            trayIcon = null;
        }
    }
}
