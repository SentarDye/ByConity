package com.byconity.assistant.util;

import com.byconity.assistant.model.AppSettings;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/**
 * 多显示器窗口边界校正：防止窗口越界到屏幕外或尺寸超出最小限制。
 */
public final class WindowGeometry {

    public static final double MIN_WIDTH = 820;
    public static final double MIN_HEIGHT = 560;

    private WindowGeometry() {
    }

    public static void apply(Stage stage, AppSettings s) {
        double w = s.windowWidth == null ? 1060 : s.windowWidth;
        double h = s.windowHeight == null ? 720 : s.windowHeight;
        w = Math.max(MIN_WIDTH, w);
        h = Math.max(MIN_HEIGHT, h);

        List<Rectangle2D> screens = screens();
        if (screens.isEmpty()) {
            stage.setWidth(w);
            stage.setHeight(h);
            stage.centerOnScreen();
            return;
        }

        // 找到包含左上角或大部分区域的显示器；否则使用主显示器
        double x = s.windowX == null ? Double.NaN : s.windowX;
        double y = s.windowY == null ? Double.NaN : s.windowY;
        Rectangle2D target = null;
        if (!Double.isNaN(x) && !Double.isNaN(y)) {
            for (Rectangle2D r : screens) {
                if (r.contains(x + 40, y + 40)) {
                    target = r;
                    break;
                }
            }
        }
        if (target == null) {
            target = Screen.getPrimary() != null ? Screen.getPrimary().getVisualBounds() : screens.get(0);
            x = target.getMinX() + Math.max(0, (target.getWidth() - w) / 2);
            y = target.getMinY() + Math.max(0, (target.getHeight() - h) / 2);
        }

        // 限制最大不超过可用屏幕尺寸
        w = Math.min(w, target.getWidth() - 20);
        h = Math.min(h, target.getHeight() - 20);
        w = Math.max(MIN_WIDTH, w);
        h = Math.max(MIN_HEIGHT, h);

        // 保证标题栏与至少一部分窗口在可视区域内
        x = Math.max(target.getMinX(), Math.min(x, target.getMaxX() - 120));
        y = Math.max(target.getMinY(), Math.min(y, target.getMaxY() - 80));

        stage.setX(x);
        stage.setY(y);
        stage.setWidth(w);
        stage.setHeight(h);
    }

    public static void remember(Stage stage, AppSettings s) {
        s.windowX = stage.getX();
        s.windowY = stage.getY();
        s.windowWidth = stage.getWidth();
        s.windowHeight = stage.getHeight();
    }

    private static List<Rectangle2D> screens() {
        List<Rectangle2D> list = new ArrayList<>();
        try {
            for (Screen sc : Screen.getScreens()) {
                list.add(sc.getVisualBounds());
            }
        } catch (Exception e) {
            // 读取显示器信息失败时按无屏幕信息处理
        }
        return list;
    }
}
