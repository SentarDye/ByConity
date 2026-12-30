package com.byconity.assistant.ui;

import com.byconity.assistant.data.ContentRepository;
import com.byconity.assistant.model.AppSettings;
import com.byconity.assistant.util.SettingsStore;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.function.Consumer;

/** 应用设置面板：外观与关于；修改即生效并持久化。 */
public final class SettingsDialog {

    private static final String DEVELOPER = "sentar";
    private static final String DEV_EMAIL = "1633654527@qq.com";

    private final Stage dialog;
    private final AppSettings settings;
    private final Consumer<AppSettings> onApply;
    private final ContentRepository repo;

    public SettingsDialog(Stage owner, AppSettings settings, ContentRepository repo,
                          Consumer<AppSettings> onApply) {
        this.settings = settings;
        this.repo = repo;
        this.onApply = onApply;

        dialog = DialogSupport.createDialog(owner);

        VBox panel = new VBox(12);
        panel.setPrefWidth(588);
        panel.setPadding(new Insets(2, 10, 6, 10));

        HBox bar = DialogSupport.titleBar(dialog, "应用设置", settings);

        VBox content = new VBox(9);
        content.getChildren().addAll(buildLookSection(), divider(), buildAgentSection(), divider(), buildAboutSection());

        ScrollPane scroll = new ScrollPane(content);
        scroll.getStyleClass().add("settings-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        panel.getChildren().addAll(bar, scroll);

        StackPane root = DialogSupport.glassRoot(settings);
        root.getChildren().add(panel);

        Scene scene = new Scene(root, 620, 480);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        scene.getStylesheets().add("/css/app.css");
        dialog.setScene(scene);
        DialogSupport.show(dialog, owner);
    }

    /** 外观：主题、背景透明度、字体大小。 */
    private VBox buildLookSection() {
        GridPane grid = settingsGrid();

        ComboBox<String> theme = new ComboBox<>();
        theme.getItems().addAll("浅色主题", "深色主题");
        theme.setValue(AppSettings.THEME_DARK.equals(settings.theme) ? "深色主题" : "浅色主题");
        theme.setPrefWidth(180);
        theme.valueProperty().addListener((o, a, b) -> {
            settings.theme = "深色主题".equals(b) ? AppSettings.THEME_DARK : AppSettings.THEME_LIGHT;
            apply();
        });
        grid.add(rowLabel("界面主题"), 0, 0);
        grid.add(theme, 1, 0);

        Slider opacity = new Slider(AppSettings.MIN_OPACITY, AppSettings.MAX_OPACITY, settings.backgroundOpacity);
        opacity.setShowTickLabels(false);
        Label opacityVal = valueLabel(Math.round(settings.backgroundOpacity * 100) + "%");
        HBox opBox = new HBox(12, opacity, opacityVal);
        opBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(opacity, Priority.ALWAYS);
        opacity.valueProperty().addListener((o, a, b) -> {
            settings.backgroundOpacity = b.doubleValue();
            opacityVal.setText(Math.round(b.doubleValue() * 100) + "%");
            apply();
        });
        grid.add(rowLabel("背景透明度"), 0, 1);
        grid.add(opBox, 1, 1);

        Slider font = new Slider(AppSettings.MIN_FONT_SIZE, AppSettings.MAX_FONT_SIZE, settings.fontSize);
        font.setMajorTickUnit(1);
        font.setSnapToTicks(true);
        font.setShowTickMarks(true);
        Label fontVal = valueLabel(settings.fontSize + " px");
        HBox fontBox = new HBox(12, font, fontVal);
        fontBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(font, Priority.ALWAYS);
        font.valueProperty().addListener((o, a, b) -> {
            settings.fontSize = b.intValue();
            fontVal.setText(b.intValue() + " px");
            apply();
        });
        grid.add(rowLabel("字体大小"), 0, 2);
        grid.add(fontBox, 1, 2);

        VBox section = new VBox(8, sectionTitle("外观"), grid);
        return section;
    }

    /** 智能体：Coze 部署接口的 Access Token。 */
    private VBox buildAgentSection() {
        GridPane grid = settingsGrid();
        javafx.scene.control.PasswordField token = new javafx.scene.control.PasswordField();
        token.getStyleClass().add("agent-token-field");
        token.setPromptText("粘贴 Access Token");
        token.setText(settings.agentToken == null ? "" : settings.agentToken);
        token.setPrefWidth(330);
        javafx.animation.PauseTransition debounce = new javafx.animation.PauseTransition(javafx.util.Duration.millis(450));
        debounce.setOnFinished(e -> {
            settings.agentToken = token.getText() == null ? "" : token.getText().trim();
            SettingsStore.save(settings);
        });
        token.textProperty().addListener((o, a, b) -> debounce.playFromStart());
        grid.add(rowLabel("Access Token"), 0, 0);
        grid.add(token, 1, 0);

        Label hint = new Label("悬浮机器人通过 " + settings.agentUrl + " 提问（项目 ID " + settings.agentProjectId
                + "），同一会话内自动保留上下文。Token 仅保存在本机，留空时提问会提示先配置。");
        hint.getStyleClass().add("settings-hint");
        hint.setWrapText(true);
        hint.setMaxWidth(540);
        return new VBox(8, sectionTitle("智能体"), grid, hint);
    }

    /** 关于：版本、内容数据、运行环境、开发者信息。 */
    private VBox buildAboutSection() {
        Label l1 = aboutLine("ByConity辅助  v1.0.0   ·   离线学习工具，无注册登录、无联网依赖");
        Label l2 = aboutLine("内容数据 " + repo.contentVersion + "（" + repo.entries.size() + " 条内容：SQL 语句 / 数据类型 / 函数）   ·   文档依据："
                + repo.docSource);
        Label l3 = aboutLine("运行环境  JDK " + System.getProperty("java.version")
                + "   ·   JavaFX " + System.getProperty("javafx.version", "内置"));

        Label devLabel = new Label("开发者：" + DEVELOPER);
        devLabel.getStyleClass().add("settings-dev");
        Label mailLabel = new Label(DEV_EMAIL);
        mailLabel.getStyleClass().add("settings-mail");

        Button copyMail = new Button("复制邮箱");
        copyMail.getStyleClass().add("link-btn");
        copyMail.setOnAction(e -> {
            ClipboardContent cc = new ClipboardContent();
            cc.putString(DEV_EMAIL);
            Clipboard.getSystemClipboard().setContent(cc);
            if (dialog.getScene() != null) {
                Toast.show(dialog.getScene().getRoot(), "已复制邮箱地址");
            }
        });

        Region spring = new Region();
        HBox.setHgrow(spring, Priority.ALWAYS);
        HBox devRow = new HBox(6, devLabel, mailLabel, spring, copyMail);
        devRow.setAlignment(Pos.CENTER_LEFT);
        devRow.setPadding(new Insets(8, 0, 0, 0));

        VBox about = new VBox(4, l1, l2, l3, devRow);
        return new VBox(6, sectionTitle("关于"), about);
    }

    private void apply() {
        SettingsStore.save(settings);
        onApply.accept(settings);
        DialogSupport.syncTheme(dialog, settings);
    }

    private static GridPane settingsGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(10);
        ColumnConstraints c0 = new ColumnConstraints(118);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(c0, c1);
        return grid;
    }

    private static Label sectionTitle(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("settings-section");
        return l;
    }

    private static Region divider() {
        Region r = new Region();
        r.getStyleClass().add("settings-divider");
        r.setMinHeight(1);
        r.setPrefHeight(1);
        r.setMaxHeight(1);
        return r;
    }

    private static Label rowLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("settings-label");
        return l;
    }

    private static Label valueLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("settings-value");
        return l;
    }

    private static Label aboutLine(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("settings-hint");
        l.setWrapText(true);
        return l;
    }
}
