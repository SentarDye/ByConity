package com.byconity.assistant.util;

import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 统一加载项目专属图标资源；代码中不使用 Java 默认图标。
 */
public final class IconFactory {

    public static final String ICO = "/icons/byconity.ico";
    public static final String PNG_16 = "/icons/byconity-16.png";
    public static final String PNG_32 = "/icons/byconity-32.png";
    public static final String PNG_48 = "/icons/byconity-48.png";
    public static final String PNG_64 = "/icons/byconity-64.png";
    public static final String PNG_128 = "/icons/byconity-128.png";
    public static final String PNG_256 = "/icons/byconity-256.png";

    private IconFactory() {
    }

    public static Image image(String resource) {
        InputStream in = IconFactory.class.getResourceAsStream(resource);
        if (in == null) {
            throw new IllegalStateException("缺少应用图标资源: " + resource);
        }
        try (in) {
            return new Image(in);
        } catch (Exception e) {
            throw new IllegalStateException("加载图标失败: " + resource, e);
        }
    }

    /** 为窗口设置多尺寸专属图标（标题栏 + 任务栏）。 */
    public static void applyTo(Stage stage) {
        List<Image> icons = new ArrayList<>();
        for (String r : new String[]{PNG_16, PNG_32, PNG_48, PNG_64, PNG_128, PNG_256}) {
            try {
                icons.add(image(r));
            } catch (Exception e) {
                // 跳过加载失败的单尺寸图标，其余尺寸继续使用
            }
        }
        if (icons.isEmpty()) {
            throw new IllegalStateException("没有任何可用窗口图标");
        }
        stage.getIcons().setAll(icons);
    }

    /** 托盘图标使用 32px PNG。 */
    public static java.awt.Image trayImage() {
        try (InputStream in = IconFactory.class.getResourceAsStream(PNG_32)) {
            if (in == null) {
                throw new IllegalStateException("缺少托盘图标: " + PNG_32);
            }
            return javax.imageio.ImageIO.read(in);
        } catch (Exception e) {
            throw new IllegalStateException("加载托盘图标失败", e);
        }
    }
}
