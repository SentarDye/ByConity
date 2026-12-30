package com.byconity.assistant.ui;

import com.byconity.assistant.data.ContentRepository;
import com.byconity.assistant.model.AppSettings;
import com.byconity.assistant.model.SqlEntry;
import com.byconity.assistant.util.IconFactory;
import com.byconity.assistant.util.SettingsStore;
import com.byconity.assistant.util.SqlHighlighter;
import com.byconity.assistant.util.TrayManager;
import com.byconity.assistant.util.WindowGeometry;
import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 主界面控制器：语句 / 数据类型 / 函数模块 + 关键词列表 + 详情区 + 全部交互。 */
public final class MainController {

    private final Stage stage;
    private final AppSettings settings;
    private final ContentRepository repo;
    private final TrayManager tray;

    private StackPane root;
    private TextField searchField;
    private ListView<SqlEntry> keywordList;
    private VBox detailBox;
    private ScrollPane detailScroll;
    private Label statusLabel;
    private ToggleButton favFilter;
    private String activeModule = "ALL";
    private SqlEntry selected;
    private AgentOverlay agentOverlay;

    public MainController(Stage stage, AppSettings settings, ContentRepository repo, TrayManager tray) {
        this.stage = stage;
        this.settings = settings;
        this.repo = repo;
        this.tray = tray;
    }

    public void build() {
        stage.setTitle("ByConity辅助");
        stage.initStyle(StageStyle.TRANSPARENT);
        IconFactory.applyTo(stage);
        stage.setMinWidth(WindowGeometry.MIN_WIDTH);
        stage.setMinHeight(WindowGeometry.MIN_HEIGHT);
        stage.setResizable(true);

        root = new StackPane();
        root.getStyleClass().add("glass-panel");
        root.setPadding(new Insets(8));

        BorderPane shell = new BorderPane();
        shell.setTop(createTitleBar());
        shell.setCenter(createCenter());
        shell.setBottom(createStatusBar());
        root.getChildren().add(shell);

        // 悬浮智能体入口（圆形机器人 + 对话浮层），位于主界面之上、缩放热区之下
        agentOverlay = new AgentOverlay(root, settings, this::openSettings);
        root.getChildren().addAll(agentOverlay.nodes());

        installResizeEdges();

        Scene scene = new Scene(root, 1060, 720, Color.TRANSPARENT);
        scene.getStylesheets().add("/css/app.css");
        stage.setScene(scene);

        WindowGeometry.apply(stage, settings);
        applySettings();

        stage.setOnCloseRequest(e -> {
            if (tray.install(stage, settings,
                    this::toggleWindow, this::setAlwaysOnTop, this::exitApp)) {
                e.consume();
                WindowGeometry.remember(stage, settings);
                SettingsStore.save(settings);
                stage.hide();
                tray.showMessage("ByConity辅助", "已最小化到托盘，双击托盘图标可恢复");
            } else {
                WindowGeometry.remember(stage, settings);
                SettingsStore.save(settings);
                tray.uninstall();
            }
        });
        stage.setOnShowing(e -> WindowGeometry.apply(stage, settings));

        refreshList();
        SqlEntry initial = repo.byId(settings.recent.isEmpty() ? "ddl-create-table" : settings.recent.get(0));
        if (initial == null && !repo.entries.isEmpty()) {
            initial = repo.entries.get(0);
        }
        if (initial != null) {
            selectEntry(initial, false);
        }
    }

    private HBox createTitleBar() {
        HBox bar = new HBox(10);
        bar.getStyleClass().add("title-bar");
        bar.setAlignment(Pos.CENTER_LEFT);

        ImageView logo = new ImageView(IconFactory.image(IconFactory.PNG_32));
        logo.setFitWidth(28);
        logo.setFitHeight(28);
        logo.setPreserveRatio(true);

        VBox brand = new VBox(0);
        Label appName = new Label("ByConity辅助");
        appName.getStyleClass().add("brand-title");
        Label sub = new Label("SQL 语句 · 数据类型 · 函数速查");
        sub.getStyleClass().add("brand-sub");
        brand.getChildren().addAll(appName, sub);
        brand.setMinWidth(Region.USE_PREF_SIZE);

        Region gap = new Region();
        gap.setMinWidth(16);

        HBox searchBox = new HBox(6);
        searchBox.getStyleClass().add("search-box");
        searchBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(searchBox, Priority.ALWAYS);
        searchBox.setPrefWidth(420);
        searchBox.setMinWidth(150);
        searchBox.setMaxWidth(420);
        Label searchIcon = new Label("⌕");
        searchIcon.getStyleClass().add("brand-sub");
        searchField = new TextField();
        searchField.getStyleClass().add("search-field");
        searchField.setPromptText("搜索关键词、语法、示例…");
        searchField.setPrefWidth(260);
        searchField.setMinWidth(60);
        searchField.textProperty().addListener((o, a, b) -> refreshList());
        searchBox.getChildren().addAll(searchIcon, searchField);

        favFilter = new ToggleButton("★ 收藏");
        favFilter.getStyleClass().add("toggle-chip");
        favFilter.setMinWidth(Region.USE_PREF_SIZE);
        favFilter.setOnAction(e -> refreshList());

        Button quizBtn = new Button("自测");
        quizBtn.getStyleClass().add("toggle-chip");
        quizBtn.setMinWidth(Region.USE_PREF_SIZE);
        quizBtn.setOnAction(e -> new QuizDialog(stage, repo, settings, id -> {
            SqlEntry entry = repo.byId(id);
            if (entry != null) {
                activeModule = "ALL";
                searchField.clear();
                selectEntry(entry, true);
            }
        }));

        Button settingsBtn = new Button("设置");
        settingsBtn.getStyleClass().add("toggle-chip");
        settingsBtn.setMinWidth(Region.USE_PREF_SIZE);
        settingsBtn.setOnAction(e -> openSettings());

        HBox winBtns = new HBox(2);
        winBtns.setAlignment(Pos.CENTER_RIGHT);
        winBtns.setMinWidth(Region.USE_PREF_SIZE);
        Button close = new Button("✕");
        close.getStyleClass().addAll("icon-btn", "close");
        close.setTooltip(new javafx.scene.control.Tooltip("关闭"));
        close.setOnAction(e -> stage.fireEvent(
                new javafx.stage.WindowEvent(stage, javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST)));
        winBtns.getChildren().add(close);

        // 弹性空白：保证窗口变宽时右上角关闭按钮始终贴靠右边缘
        Region spring = new Region();
        HBox.setHgrow(spring, Priority.ALWAYS);
        spring.setMinWidth(0);

        bar.getChildren().addAll(logo, brand, gap, searchBox, favFilter, quizBtn, settingsBtn, spring, winBtns);
        installTitleDrag(bar);
        return bar;
    }

    private SplitPane createCenter() {
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.28);
        split.setPadding(new Insets(4, 0, 6, 0));

        VBox sidebar = new VBox(4);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(260);
        sidebar.setMinWidth(210);

        Label modLabel = new Label("内容模块");
        modLabel.getStyleClass().add("module-label");
        sidebar.getChildren().add(modLabel);

        ToggleGroup group = new ToggleGroup();
        ToggleButton allBtn = moduleButton("全部", repo.entries.size(), "ALL", group);
        sidebar.getChildren().add(allBtn);
        for (ContentRepository.Module m : repo.modules) {
            sidebar.getChildren().add(moduleButton(m.name() + " · " + m.cn(),
                    repo.byModule(m.id()).size(), m.id(), group));
        }
        sidebar.getChildren().add(new Separator());

        HBox kwHeader = new HBox(6);
        kwHeader.setAlignment(Pos.CENTER_LEFT);
        kwHeader.setPadding(new Insets(2, 8, 0, 8));
        Label kwLabel = new Label("关键词");
        kwLabel.getStyleClass().add("module-label");
        kwLabel.setPadding(Insets.EMPTY);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label countLabel = new Label();
        countLabel.getStyleClass().add("settings-hint");
        kwHeader.getChildren().addAll(kwLabel, sp, countLabel);
        sidebar.getChildren().add(kwHeader);

        keywordList = new ListView<>();
        keywordList.getStyleClass().add("keyword-list");
        keywordList.setPlaceholder(new Label("没有匹配的关键词"));
        VBox.setVgrow(keywordList, Priority.ALWAYS);
        keywordList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(SqlEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                HBox row = new HBox(6);
                row.setAlignment(Pos.CENTER_LEFT);
                Label star = new Label(settings.favorites.contains(item.id) ? "★" : "☆");
                star.getStyleClass().add("star");
                if (!settings.favorites.contains(item.id)) {
                    star.setOpacity(0.35);
                }
                VBox text = new VBox(1);
                Label kw = new Label(item.keyword);
                kw.getStyleClass().add("kw-name");
                Label sub = new Label(item.title);
                sub.getStyleClass().add("kw-sub");
                text.getChildren().addAll(kw, sub);
                Region r = new Region();
                HBox.setHgrow(r, Priority.ALWAYS);
                Label pending = item.isPending() ? new Label("待核对") : new Label("");
                pending.getStyleClass().add("pending-dot");
                row.getChildren().addAll(star, text, r, pending);
                setGraphic(row);
                setText(null);
            }
        });
        keywordList.getSelectionModel().selectedItemProperty().addListener(
                (ObservableValue<? extends SqlEntry> o, SqlEntry a, SqlEntry b) -> {
                    if (b != null) {
                        selectEntry(b, true);
                    }
                });
        sidebar.getChildren().add(keywordList);
        sidebar.setUserData(countLabel);

        detailScroll = new ScrollPane();
        detailScroll.getStyleClass().add("detail-scroll");
        detailScroll.setFitToWidth(true);
        detailScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        detailBox = new VBox(14);
        detailBox.getStyleClass().add("detail-content");
        detailScroll.setContent(detailBox);

        split.getItems().addAll(sidebar, detailScroll);
        return split;
    }

    private ToggleButton moduleButton(String text, int count, String id, ToggleGroup group) {
        ToggleButton btn = new ToggleButton();
        btn.getStyleClass().add("module-tab");
        btn.setToggleGroup(group);
        btn.setUserData(id);
        btn.setAlignment(Pos.CENTER_LEFT);
        btn.setMaxWidth(Double.MAX_VALUE);
        Label name = new Label(text);
        Label c = new Label(String.valueOf(count));
        c.getStyleClass().add("module-count");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox box = new HBox(6, name, sp, c);
        box.setAlignment(Pos.CENTER_LEFT);
        btn.setGraphic(box);
        btn.setSelected("ALL".equals(id));
        btn.setOnAction(e -> {
            activeModule = id;
            refreshList();
        });
        return btn;
    }

    private HBox createStatusBar() {
        HBox bar = new HBox(12);
        bar.getStyleClass().add("status-bar");
        bar.setAlignment(Pos.CENTER_LEFT);
        statusLabel = new Label("已就绪 · 全部内容离线可用");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Label version = new Label("v1.0.0  |  内容数据 " + repo.contentVersion +
                "  |  蓝色=固定语法  橙色=可替换  灰色=注释");
        bar.getChildren().addAll(statusLabel, sp, version);
        return bar;
    }

    private void refreshList() {
        String q = searchField == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        List<SqlEntry> filtered = new ArrayList<>();
        for (SqlEntry e : repo.entries) {
            if (!"ALL".equals(activeModule) && !e.module.equals(activeModule)) {
                continue;
            }
            if (favFilter != null && favFilter.isSelected() && !settings.favorites.contains(e.id)) {
                continue;
            }
            if (!q.isEmpty() && !e.searchableText().contains(q)) {
                continue;
            }
            filtered.add(e);
        }
        keywordList.setItems(FXCollections.observableArrayList(filtered));
        VBox sidebar = (VBox) keywordList.getParent();
        if (sidebar != null && sidebar.getUserData() instanceof Label count) {
            count.setText(filtered.size() + " 项");
        }
        statusLabel.setText("当前显示 " + filtered.size() + " / " + repo.entries.size() +
                " 个关键词 · 收藏 " + settings.favorites.size() + " · 已学 " + settings.learned.size());
        if (selected != null && filtered.contains(selected)) {
            keywordList.getSelectionModel().select(selected);
        } else if (!filtered.isEmpty()) {
            keywordList.getSelectionModel().select(0);
        }
    }

    private void selectEntry(SqlEntry entry, boolean track) {
        this.selected = entry;
        detailBox.getChildren().clear();
        detailScroll.setVvalue(0);

        HBox head = new HBox(10);
        head.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(entry.keyword);
        title.getStyleClass().add("detail-title");
        Label status = new Label(entry.statusLabel());
        status.getStyleClass().addAll("badge",
                entry.isPending() ? "badge-pending" : "badge-verified");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        boolean fav = settings.favorites.contains(entry.id);
        Button favBtn = new Button(fav ? "★ 已收藏" : "☆ 收藏");
        favBtn.getStyleClass().add("btn");
        favBtn.setOnAction(e -> {
            if (settings.favorites.contains(entry.id)) {
                settings.favorites.remove(entry.id);
            } else {
                settings.favorites.add(entry.id);
            }
            SettingsStore.save(settings);
            selectEntry(entry, false);
            refreshList();
        });
        boolean learned = settings.learned.contains(entry.id);
        Button learnedBtn = new Button(learned ? "✓ 已掌握" : "标记已掌握");
        learnedBtn.getStyleClass().add("btn");
        if (learned) {
            learnedBtn.getStyleClass().add("btn-active");
            learnedBtn.setTooltip(new javafx.scene.control.Tooltip("再次点击可取消掌握标记"));
        } else {
            learnedBtn.setTooltip(new javafx.scene.control.Tooltip("点击标记为已掌握"));
        }
        learnedBtn.setOnAction(e -> {
            boolean nowLearned = SettingsStore.toggleLearned(settings, entry.id);
            selectEntry(entry, false);
            refreshList();
            Toast.show(root, nowLearned ? "已记录学习进度" : "已取消掌握标记");
        });
        head.getChildren().addAll(title, status, sp, favBtn, learnedBtn);
        detailBox.getChildren().add(head);

        Label sub = new Label(entry.module + " · " + entry.title + "   [" + entry.version + "]");
        sub.getStyleClass().add("version-tag");
        detailBox.getChildren().add(sub);

        Label summary = new Label(entry.summary);
        summary.getStyleClass().add("detail-summary");
        detailBox.getChildren().add(summary);

        if (entry.isPending()) {
            Label banner = new Label("⚠ 待核对 / 版本差异：ByConity 官方 SQL 语句文档未收录该语法。本条目不提供未经核实的语法模板，请以目标集群版本官方文档或 EXPLAIN SYNTAX 实测为准。");
            banner.getStyleClass().add("pending-banner");
            detailBox.getChildren().add(banner);
        }

        detailBox.getChildren().add(card("语法", syntaxFlow(entry.syntax)));

        if (!entry.examples.isEmpty()) {
            VBox exCard = card("示例 SQL（蓝色=固定语法，橙色=可替换内容，灰色=注释）");
            for (int i = 0; i < entry.examples.size(); i++) {
                SqlEntry.Example ex = entry.examples.get(i);
                Label exTitle = new Label((i + 1) + ". " + ex.title());
                exTitle.getStyleClass().add("settings-label");
                TextFlow flow = SqlHighlighter.fromSegments(ex.segments());
                Button copy = new Button("复制 SQL");
                copy.getStyleClass().addAll("btn", "btn-primary");
                copy.setOnAction(e -> {
                    String sql = SqlHighlighter.executableSql(ex.segments());
                    ClipboardContent cc = new ClipboardContent();
                    cc.putString(sql);
                    Clipboard.getSystemClipboard().setContent(cc);
                    Toast.show(root, "已复制可执行 SQL");
                });
                HBox exHead = new HBox(8, exTitle, new Region(), copy);
                HBox.setHgrow(exHead.getChildren().get(1), Priority.ALWAYS);
                exHead.setAlignment(Pos.CENTER_LEFT);
                exCard.getChildren().addAll(exHead, flow);
            }
            detailBox.getChildren().add(exCard);
        }

        if (!entry.params.isEmpty()) {
            VBox pCard = card("参数说明");
            GridPane grid = new GridPane();
            grid.setHgap(12);
            grid.setVgap(6);
            ColumnConstraints c0 = new ColumnConstraints(210);
            ColumnConstraints c1 = new ColumnConstraints();
            c1.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().addAll(c0, c1);
            for (int i = 0; i < entry.params.size(); i++) {
                SqlEntry.Param p = entry.params.get(i);
                Label name = new Label(p.name());
                name.getStyleClass().add("param-name");
                name.setWrapText(true);
                Label desc = new Label(p.desc());
                desc.getStyleClass().add("param-desc");
                grid.add(name, 0, i);
                grid.add(desc, 1, i);
            }
            pCard.getChildren().add(grid);
            detailBox.getChildren().add(pCard);
        }

        if (!entry.notes.isEmpty()) {
            detailBox.getChildren().add(bulletCard("注意事项", entry.notes));
        }
        if (!entry.errors.isEmpty()) {
            detailBox.getChildren().add(bulletCard("常见错误", entry.errors));
        }

        Label doc = new Label("文档依据：" + entry.docRef + "   |   适用版本：" + entry.version);
        doc.getStyleClass().add("settings-hint");
        doc.setWrapText(true);
        detailBox.getChildren().add(doc);

        if (track) {
            SettingsStore.noteRecent(settings, entry.id);
            statusLabel.setText("正在学习：" + entry.keyword + " · " + entry.title);
        }
    }

    private static TextFlow syntaxFlow(String syntax) {
        TextFlow flow = SqlHighlighter.fromPlainSql(syntax);
        flow.getStyleClass().add("sql-flow");
        return flow;
    }

    private static VBox card(String title, Node... content) {
        VBox box = new VBox(8);
        box.getStyleClass().add("card");
        Label t = new Label(title);
        t.getStyleClass().add("card-title");
        box.getChildren().add(t);
        box.getChildren().addAll(content);
        return box;
    }

    private static VBox bulletCard(String title, List<String> items) {
        VBox box = card(title);
        for (String s : items) {
            Label l = new Label("•  " + s);
            l.getStyleClass().add("bullet-text");
            box.getChildren().add(l);
        }
        return box;
    }

    public void applySettings() {
        String dark = AppSettings.THEME_DARK.equals(settings.theme) ? "theme-dark" : "theme-light";
        root.getStyleClass().removeAll("theme-dark", "theme-light");
        root.getStyleClass().add(dark);
        String rgb = AppSettings.THEME_DARK.equals(settings.theme) ? "30,39,56" : "255,255,255";
        root.setStyle("-fx-background-color: rgba(" + rgb + "," +
                String.format("%.3f", settings.backgroundOpacity) +
                "); -fx-font-size: " + settings.fontSize + "px;");
        stage.setAlwaysOnTop(settings.alwaysOnTop);
        tray.updatePinLabel(settings.alwaysOnTop);
        SettingsStore.save(settings);
    }

    public void setAlwaysOnTop(boolean value) {
        settings.alwaysOnTop = value;
        applySettings();
        Toast.show(root, value ? "已开启始终置顶" : "已关闭始终置顶");
    }

    public void toggleWindow() {
        if (stage.isShowing()) {
            WindowGeometry.remember(stage, settings);
            SettingsStore.save(settings);
            stage.hide();
        } else {
            WindowGeometry.apply(stage, settings);
            stage.show();
            stage.toFront();
            stage.requestFocus();
        }
    }

    public void exitApp() {
        WindowGeometry.remember(stage, settings);
        SettingsStore.save(settings);
        tray.uninstall();
        Platform.exit();
    }

    private void openSettings() {
        new SettingsDialog(stage, settings, repo, s -> applySettings());
    }

    private void installTitleDrag(HBox bar) {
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
            if (n instanceof javafx.scene.control.ButtonBase
                    || n instanceof javafx.scene.control.TextInputControl
                    || n instanceof javafx.scene.control.Slider
                    || n instanceof javafx.scene.control.ComboBox<?>) {
                return true;
            }
            n = n.getParent();
        }
        return false;
    }

    /**
     * 8 个透明边缘/角落，保证 TRANSPARENT 无边框窗口可自由缩放。
     * 关键点：使用 setManaged(false) + 显式 relocate/resize，避免 StackPane 把热区拉伸到整个窗口，
     * 否则最上层热区会覆盖所有按钮并导致光标始终为斜向。热区严格限制在 root 的 8px padding 外圈。
     */
    private void installResizeEdges() {
        // 先四条边、后四个角，保证角落光标优先
        addEdge("N", Cursor.V_RESIZE);
        addEdge("S", Cursor.V_RESIZE);
        addEdge("W", Cursor.H_RESIZE);
        addEdge("E", Cursor.H_RESIZE);
        addEdge("NW", Cursor.NW_RESIZE);
        addEdge("NE", Cursor.NE_RESIZE);
        addEdge("SW", Cursor.SW_RESIZE);
        addEdge("SE", Cursor.SE_RESIZE);
    }

    private void addEdge(String dir, Cursor cursor) {
        Pane edge = new Pane();
        edge.getStyleClass().add("resize-edge");
        edge.setCursor(cursor);
        edge.setManaged(false);
        root.getChildren().add(edge);

        final double thickness = 8.0;  // 与 .glass-panel 的 padding 一致
        final double corner = 12.0;
        Runnable layout = () -> {
            double rw = root.getWidth();
            double rh = root.getHeight();
            switch (dir) {
                case "N"  -> { edge.relocate(0, 0);               edge.resize(rw, thickness); }
                case "S"  -> { edge.relocate(0, rh - thickness);  edge.resize(rw, thickness); }
                case "W"  -> { edge.relocate(0, thickness);       edge.resize(thickness, Math.max(0, rh - 2 * thickness)); }
                case "E"  -> { edge.relocate(rw - thickness, thickness); edge.resize(thickness, Math.max(0, rh - 2 * thickness)); }
                case "NW" -> { edge.relocate(0, 0);               edge.resize(corner, corner); }
                case "NE" -> { edge.relocate(rw - corner, 0);     edge.resize(corner, corner); }
                case "SW" -> { edge.relocate(0, rh - corner);     edge.resize(corner, corner); }
                case "SE" -> { edge.relocate(rw - corner, rh - corner); edge.resize(corner, corner); }
                default   -> { edge.relocate(0, 0);               edge.resize(0, 0); }
            }
        };
        root.widthProperty().addListener((o, a, b) -> layout.run());
        root.heightProperty().addListener((o, a, b) -> layout.run());
        layout.run();

        // 按下瞬间的锚点：屏幕坐标 + 窗口位置 + 窗口尺寸。
        // 拖动过程中所有结果都从该锚点一次性算出，绝不基于 stage 当前 X/Y 累加，
        // 否则每来一个 drag 事件都会重复叠加位移，窗口会沿拖动方向越跑越快并冲出屏幕。
        final double[] anchor = new double[6];
        edge.setOnMousePressed(e -> {
            anchor[0] = e.getScreenX();
            anchor[1] = e.getScreenY();
            anchor[2] = stage.getX();
            anchor[3] = stage.getY();
            anchor[4] = stage.getWidth();
            anchor[5] = stage.getHeight();
            e.consume();
        });
        edge.setOnMouseDragged(e -> {
            double dx = e.getScreenX() - anchor[0];
            double dy = e.getScreenY() - anchor[1];
            double startX = anchor[2];
            double startY = anchor[3];
            double startW = anchor[4];
            double startH = anchor[5];
            double x = startX;
            double y = startY;
            double w = startW;
            double h = startH;
            if (dir.contains("E")) {
                w = Math.max(WindowGeometry.MIN_WIDTH, startW + dx);
            }
            if (dir.contains("S")) {
                h = Math.max(WindowGeometry.MIN_HEIGHT, startH + dy);
            }
            if (dir.contains("W")) {
                double newW = Math.max(WindowGeometry.MIN_WIDTH, startW - dx);
                x = startX + (startW - newW);
                w = newW;
            }
            if (dir.contains("N")) {
                double newH = Math.max(WindowGeometry.MIN_HEIGHT, startH - dy);
                y = startY + (startH - newH);
                h = newH;
            }
            // 先定尺寸再定位，避免右侧/下侧拖动时窗口先被搬动
            stage.setWidth(w);
            stage.setHeight(h);
            stage.setX(x);
            stage.setY(y);
            e.consume();
        });
    }
}
