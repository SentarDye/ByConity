package com.byconity.assistant.ui;

import com.byconity.assistant.model.AppSettings;
import com.byconity.assistant.util.IconFactory;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.stage.Screen;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Modality;

/**
 * 设置/自测等子面板的公共基础设施：
 * - 与软件本体保持一致的透明圆角玻璃面板、主题、字号与标题栏；
 * - 标题栏可拖拽移动；
 * - Z 层级始终压过所属主窗口、但不同步提升为"所有软件之上"（仅在用户开启主窗口置顶时同处顶层带），
 *   避免主窗口置顶后子面板被压在下方造成模态死锁。
 */
public final class DialogSupport {

    private DialogSupport() {
    }

    public static Stage createDialog(Stage owner) {
        Stage dialog = new Stage(StageStyle.TRANSPARENT);
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        IconFactory.applyTo(dialog);
        dialog.setResizable(false);

        // 主窗口置顶状态变化时，子面板同步跟随，并重新抬到主窗口之上
        syncLayer(owner, dialog);
        javafx.beans.value.ChangeListener<Boolean> topListener = (o, a, b) -> {
            syncLayer(owner, dialog);
            if (dialog.isShowing()) {
                dialog.toFront();
            }
        };
        owner.alwaysOnTopProperty().addListener(topListener);
        dialog.setOnHidden(e -> owner.alwaysOnTopProperty().removeListener(topListener));
        return dialog;
    }

    private static void syncLayer(Stage owner, Stage dialog) {
        boolean top = owner.isAlwaysOnTop();
        if (top) {
            // 先降后升，确保进入 topmost 带最上层，压过同样置顶的主窗口
            if (dialog.isAlwaysOnTop()) {
                dialog.setAlwaysOnTop(false);
            }
            dialog.setAlwaysOnTop(true);
        } else {
            dialog.setAlwaysOnTop(false);
        }
    }

    /** 与软件本体一致的半透明圆角根容器。 */
    public static StackPane glassRoot(AppSettings settings) {
        StackPane root = new StackPane();
        root.getStyleClass().add("glass-panel");
        root.getStyleClass().add(AppSettings.THEME_DARK.equals(settings.theme) ? "theme-dark" : "theme-light");
        root.setPadding(new Insets(8));
        applyBackground(root, settings);
        return root;
    }

    public static void applyBackground(StackPane root, AppSettings settings) {
        String rgb = AppSettings.THEME_DARK.equals(settings.theme) ? "30,39,56" : "255,255,255";
        root.setStyle("-fx-background-color: rgba(" + rgb + "," +
                String.format("%.3f", settings.backgroundOpacity) +
                "); -fx-font-size: " + settings.fontSize + "px;");
    }

    /** 与软件本体一致的自定义标题栏（含专属图标、可拖拽、关闭按钮）。 */
    public static HBox titleBar(Stage dialog, String title, AppSettings settings) {
        dialog.setTitle(title);
        HBox bar = new HBox(10);
        bar.getStyleClass().add("title-bar");
        bar.setAlignment(Pos.CENTER_LEFT);

        ImageView logo = new ImageView(IconFactory.image(IconFactory.PNG_32));
        logo.setFitWidth(28);
        logo.setFitHeight(28);
        logo.setPreserveRatio(true);

        Label name = new Label(title);
        name.getStyleClass().add("brand-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button minimize = new Button("—");
        minimize.getStyleClass().add("icon-btn");
        minimize.setTooltip(new javafx.scene.control.Tooltip("最小化子面板"));
        minimize.setOnAction(e -> dialog.setIconified(true));

        Button close = new Button("✕");
        close.getStyleClass().addAll("icon-btn", "close");
        close.setTooltip(new javafx.scene.control.Tooltip("关闭"));
        close.setOnAction(e -> dialog.close());

        HBox buttons = new HBox(2, minimize, close);
        bar.getChildren().addAll(logo, name, spacer, buttons);
        installDrag(dialog, bar);
        return bar;
    }

    /** 标题栏拖拽移动（忽略按钮、输入框等控件上的按压）。 */
    public static void installDrag(Stage stage, HBox bar) {
        final double[] offset = new double[2];
        bar.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
            if (isControlDescendant(e.getTarget())) {
                return;
            }
            offset[0] = e.getScreenX() - stage.getX();
            offset[1] = e.getScreenY() - stage.getY();
            e.consume();
        });
        bar.addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> {
            if (isControlDescendant(e.getTarget())) {
                return;
            }
            stage.setX(e.getScreenX() - offset[0]);
            stage.setY(e.getScreenY() - offset[1]);
            e.consume();
        });
    }

    private static boolean isControlDescendant(Object target) {
        Node n = target instanceof Node node ? node : null;
        while (n != null) {
            if (n instanceof ButtonBase
                    || n instanceof TextInputControl
                    || n instanceof Slider
                    || n instanceof ComboBox<?>) {
                return true;
            }
            n = n.getParent();
        }
        return false;
    }

    /** 居中显示于主窗口正上方，并做屏幕边界校正；保持模态等待。 */
    public static void show(Stage dialog, Stage owner) {
        syncLayer(owner, dialog);
        dialog.show();
        javafx.geometry.Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        double x = owner.getX() + (owner.getWidth() - dialog.getWidth()) / 2;
        double y = owner.getY() + (owner.getHeight() - dialog.getHeight()) / 2;
        x = Math.max(screen.getMinX(), Math.min(x, screen.getMaxX() - dialog.getWidth()));
        y = Math.max(screen.getMinY(), Math.min(y, screen.getMaxY() - dialog.getHeight()));
        dialog.setX(x);
        dialog.setY(y);
        if (owner.isAlwaysOnTop()) {
            // 再次抬升，确保压过主窗口
            dialog.setAlwaysOnTop(false);
            dialog.setAlwaysOnTop(true);
        }
        dialog.toFront();
        dialog.requestFocus();
    }

    /** 供主窗口复用：主题与背景同步。 */
    public static void syncTheme(Stage dialog, AppSettings settings) {
        if (dialog.getScene() == null || !(dialog.getScene().getRoot() instanceof StackPane root)) {
            return;
        }
        root.getStyleClass().removeAll("theme-dark", "theme-light");
        root.getStyleClass().add(AppSettings.THEME_DARK.equals(settings.theme) ? "theme-dark" : "theme-light");
        applyBackground(root, settings);
    }
}
