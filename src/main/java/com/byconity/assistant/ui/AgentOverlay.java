package com.byconity.assistant.ui;

import com.byconity.assistant.model.AppSettings;
import com.byconity.assistant.util.AgentClient;
import com.byconity.assistant.util.SettingsStore;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * 主窗口内的悬浮智能体入口：
 * <ul>
 *   <li>圆形机器人图标，可用鼠标拖动（限制在软件可见范围内）；</li>
 *   <li>点击机器人弹出对话框；对话框按机器人周边方向（左上/左下/右上/右下/左/右/上/下）自动选择能完整容纳的位置；</li>
 *   <li>四周都放不下时，选择空间最大的方向放置对话框，并把机器人挪到合适位置；</li>
 *   <li>对话框与机器人都是主窗口内的浮层，始终完整位于软件可见范围内，不会跑出窗口。</li>
 * </ul>
 */
public final class AgentOverlay {

    public static final double ROBOT_SIZE = 52;
    private static final double GAP = 10;
    private static final double MARGIN = 10;
    private static final double PANEL_PREF_W = 360;
    private static final double PANEL_PREF_H = 428;

    private final StackPane root;
    private final AppSettings settings;
    private final Runnable onOpenSettings;

    private StackPane robot;
    private VBox panel;
    private ScrollPane scroll;
    private VBox messages;
    private TextArea input;
    private Button sendBtn;
    private Label statusLabel;

    private boolean positionInitialized;
    private boolean open;
    private boolean streaming;
    private AgentClient.Call currentCall;
    private int requestSeq;
    private VBox streamingBox;
    private Label streamingLabel;
    private final StringBuilder currentAiText = new StringBuilder();

    public AgentOverlay(StackPane root, AppSettings settings, Runnable onOpenSettings) {
        this.root = root;
        this.settings = settings;
        this.onOpenSettings = onOpenSettings;
        buildRobot();
        buildPanel();
        root.widthProperty().addListener((o, a, b) -> relayout(false));
        root.heightProperty().addListener((o, a, b) -> relayout(false));
    }

    /** 供 MainController 把机器人与对话框加入根容器（均为不受布局管理的浮层）。 */
    public Node[] nodes() {
        return new Node[]{robot, panel};
    }

    public StackPane robotNode() {
        return robot;
    }

    public VBox panelNode() {
        return panel;
    }

    public boolean isPanelOpen() {
        return open;
    }

    // ------------------------------------------------------------------ 机器人

    private void buildRobot() {
        robot = new StackPane();
        robot.getStyleClass().add("agent-robot");
        robot.setManaged(false);
        robot.setPickOnBounds(true);
        robot.setPrefSize(ROBOT_SIZE, ROBOT_SIZE);
        robot.setMinSize(ROBOT_SIZE, ROBOT_SIZE);
        robot.setMaxSize(ROBOT_SIZE, ROBOT_SIZE);
        robot.getChildren().add(robotGlyph(ROBOT_SIZE));
        javafx.scene.control.Tooltip tip = new javafx.scene.control.Tooltip("ByConity 智能助手 · 点击提问，按住可拖动");
        tip.setShowDelay(Duration.millis(450));
        javafx.scene.control.Tooltip.install(robot, tip);

        final double[] press = new double[4];
        final boolean[] dragged = {false};
        robot.setOnMousePressed(e -> {
            press[0] = e.getScreenX();
            press[1] = e.getScreenY();
            press[2] = robot.getLayoutX();
            press[3] = robot.getLayoutY();
            dragged[0] = false;
            e.consume();
        });
        robot.setOnMouseDragged(e -> {
            double dx = e.getScreenX() - press[0];
            double dy = e.getScreenY() - press[1];
            if (Math.hypot(dx, dy) > 4) {
                dragged[0] = true;
            }
            if (!dragged[0]) {
                return;
            }
            if (open) {
                closePanel();
            }
            double minX = boundsX();
            double maxX = Math.max(minX, boundsX() + boundsW() - ROBOT_SIZE);
            double minY = boundsY();
            double maxY = Math.max(minY, boundsY() + boundsH() - ROBOT_SIZE);
            robot.relocate(clamp(press[2] + dx, minX, maxX), clamp(press[3] + dy, minY, maxY));
            e.consume();
        });
        robot.setOnMouseReleased(e -> {
            if (dragged[0]) {
                saveRobotPosition();
            } else {
                togglePanel();
            }
            e.consume();
        });
    }

    /** 绘制机器人图标（纯矢量形状，白色机身 + 蓝色眼睛，随圆标居中）。 */
    static Node robotGlyph(double size) {
        double k = size / 52.0;
        Color white = Color.WHITE;
        Color eye = Color.web("#1D4ED8");

        Line antenna = new Line(26 * k, 12.5 * k, 26 * k, 17 * k);
        antenna.setStroke(white);
        antenna.setStrokeWidth(2.4 * k);
        antenna.setStrokeLineCap(StrokeLineCap.ROUND);
        Circle antennaTip = new Circle(26 * k, 10.2 * k, 2.5 * k, white);

        Rectangle earL = roundedRect(10 * k, 22.2 * k, 3.6 * k, 9.0 * k, 1.8 * k, white);
        Rectangle earR = roundedRect(38.4 * k, 22.2 * k, 3.6 * k, 9.0 * k, 1.8 * k, white);
        Rectangle head = roundedRect(13.4 * k, 16.8 * k, 25.2 * k, 19.8 * k, 7.0 * k, white);

        Circle eyeL = new Circle(21.0 * k, 25.8 * k, 2.5 * k, eye);
        Circle eyeR = new Circle(31.0 * k, 25.8 * k, 2.5 * k, eye);
        Line mouth = new Line(21.2 * k, 31.2 * k, 30.8 * k, 31.2 * k);
        mouth.setStroke(eye);
        mouth.setStrokeWidth(2.2 * k);
        mouth.setStrokeLineCap(StrokeLineCap.ROUND);

        javafx.scene.Group g = new javafx.scene.Group(antenna, antennaTip, earL, earR, head, eyeL, eyeR, mouth);
        g.setMouseTransparent(true);
        return g;
    }

    private static Rectangle roundedRect(double x, double y, double w, double h, double arc, Color fill) {
        Rectangle r = new Rectangle(x, y, w, h);
        r.setArcWidth(arc * 2);
        r.setArcHeight(arc * 2);
        r.setFill(fill);
        return r;
    }

    // ------------------------------------------------------------------ 对话框

    private void buildPanel() {
        panel = new VBox(8);
        panel.getStyleClass().add("agent-panel");
        panel.setManaged(false);
        panel.setVisible(false);
        panel.setFillWidth(true);

        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        StackPane avatar = new StackPane(robotGlyph(30));
        avatar.getStyleClass().add("agent-avatar");
        avatar.setMinSize(30, 30);
        avatar.setPrefSize(30, 30);
        avatar.setMaxSize(30, 30);
        Label title = new Label("ByConity 智能助手");
        title.getStyleClass().add("agent-title");
        statusLabel = new Label("在线 · 可提问");
        statusLabel.getStyleClass().add("agent-status");
        VBox titles = new VBox(0, title, statusLabel);
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button close = new Button("✕");
        close.getStyleClass().addAll("icon-btn", "agent-close");
        close.setTooltip(new javafx.scene.control.Tooltip("关闭对话"));
        close.setOnAction(e -> closePanel());
        header.getChildren().addAll(avatar, titles, sp, close);

        messages = new VBox(8);
        messages.getStyleClass().add("agent-messages");
        scroll = new ScrollPane(messages);
        scroll.getStyleClass().add("agent-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        input = new TextArea();
        input.getStyleClass().add("agent-input");
        input.setPromptText("输入你的问题…（Enter 发送）");
        input.setWrapText(true);
        input.setPrefRowCount(2);
        input.setMinHeight(46);
        input.setMaxHeight(46);
        input.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && !e.isShiftDown()) {
                e.consume();
                if (streaming) {
                    return;
                }
                send();
            }
        });

        sendBtn = new Button("发送");
        sendBtn.getStyleClass().addAll("btn", "btn-primary", "agent-send");
        sendBtn.setMinWidth(Region.USE_PREF_SIZE);
        sendBtn.setOnAction(e -> {
            if (streaming) {
                cancelStreaming();
            } else {
                send();
            }
        });
        HBox composer = new HBox(6, input, sendBtn);
        composer.getStyleClass().add("agent-composer");
        composer.setAlignment(Pos.BOTTOM_LEFT);
        HBox.setHgrow(input, Priority.ALWAYS);

        panel.getChildren().addAll(header, scroll, composer);
    }

    private void buildWelcome() {
        messages.getChildren().clear();
        VBox box = aiBubbleBox();
        Label hello = new Label("你好，我是 ByConity 智能助手，可以问我 ByConity 的 SQL 语句、数据类型、函数或使用问题。");
        hello.getStyleClass().add("agent-text");
        hello.setWrapText(true);
        hello.setMaxWidth(246);
        box.getChildren().add(hello);

        FlowPane chips = new FlowPane(6, 6);
        for (String q : new String[]{
                "ByConity 的四大 SQL 语句有哪些？",
                "CnchMergeTree 与 MergeTree 的区别？",
                "arrayMap 函数怎么用？"}) {
            Button chip = new Button(q);
            chip.getStyleClass().add("agent-chip");
            chip.setOnAction(e -> {
                if (streaming) {
                    return;
                }
                input.setText(q);
                send();
            });
            chips.getChildren().add(chip);
        }
        box.getChildren().add(chips);
        addRow(box, Pos.CENTER_LEFT);
    }

    // ------------------------------------------------------------------ 开关与定位

    private void togglePanel() {
        if (open) {
            closePanel();
        } else {
            openPanel();
        }
    }

    public void openPanel() {
        if (open || root.getWidth() <= 0 || root.getHeight() <= 0) {
            return;
        }
        ensureInitialRobotPosition();
        open = true;
        if (messages.getChildren().isEmpty()) {
            buildWelcome();
        }
        panel.setVisible(true);
        panel.setOpacity(0);
        relayout(false);
        FadeTransition ft = new FadeTransition(Duration.millis(140), panel);
        ft.setFromValue(0);
        ft.setToValue(1);
        ft.play();
        Platform.runLater(() -> {
            if (open) {
                input.requestFocus();
            }
        });
        scrollToBottom();
    }

    public void closePanel() {
        if (!open) {
            return;
        }
        open = false;
        panel.setVisible(false);
        if (streaming) {
            cancelStreaming();
        }
    }

    private double boundsX() {
        return MARGIN;
    }

    private double boundsY() {
        return MARGIN;
    }

    private double boundsW() {
        return Math.max(ROBOT_SIZE, root.getWidth() - 2 * MARGIN);
    }

    private double boundsH() {
        return Math.max(ROBOT_SIZE, root.getHeight() - 2 * MARGIN);
    }

    private void ensureInitialRobotPosition() {
        if (positionInitialized) {
            return;
        }
        double ax = boundsX();
        double ay = boundsY();
        double aw = boundsW();
        double ah = boundsH();
        double x = ax + aw - ROBOT_SIZE - 22;
        double y = ay + ah - ROBOT_SIZE - 58;
        if (settings.robotX != null && settings.robotY != null) {
            x = settings.robotX;
            y = settings.robotY;
        }
        robot.relocate(clamp(x, ax, Math.max(ax, ax + aw - ROBOT_SIZE)),
                clamp(y, ay, Math.max(ay, ay + ah - ROBOT_SIZE)));
        positionInitialized = true;
    }

    private void saveRobotPosition() {
        settings.robotX = robot.getLayoutX();
        settings.robotY = robot.getLayoutY();
        SettingsStore.save(settings);
    }

    /** 窗口尺寸变化或面板开关时重新计算位置，保证对话框完整留在软件可见范围内。 */
    private void relayout(boolean animateRobot) {
        double rw = root.getWidth();
        double rh = root.getHeight();
        if (rw <= 0 || rh <= 0) {
            return;
        }
        ensureInitialRobotPosition();
        double ax = boundsX();
        double ay = boundsY();
        double aw = boundsW();
        double ah = boundsH();

        double rx = clamp(robot.getLayoutX(), ax, Math.max(ax, ax + aw - ROBOT_SIZE));
        double ry = clamp(robot.getLayoutY(), ay, Math.max(ay, ay + ah - ROBOT_SIZE));
        if (rx != robot.getLayoutX() || ry != robot.getLayoutY()) {
            robot.relocate(rx, ry);
        }
        if (!open) {
            return;
        }

        double pw = Math.min(PANEL_PREF_W, aw - ROBOT_SIZE - 2 * GAP);
        if (pw < 200) {
            pw = Math.min(PANEL_PREF_W, aw);
        }
        pw = clamp(pw, Math.min(160, aw), aw);
        double ph = Math.min(PANEL_PREF_H, ah - ROBOT_SIZE - 2 * GAP);
        if (ph < 200) {
            ph = Math.min(PANEL_PREF_H, ah);
        }
        ph = clamp(ph, Math.min(160, ah), ah);

        Placement p = place(rx, ry, ROBOT_SIZE, pw, ph, ax, ay, aw, ah, GAP);
        if (p.robotX != rx || p.robotY != ry) {
            if (animateRobot) {
                Timeline tl = new Timeline(new KeyFrame(Duration.millis(180),
                        new KeyValue(robot.layoutXProperty(), p.robotX, Interpolator.EASE_BOTH),
                        new KeyValue(robot.layoutYProperty(), p.robotY, Interpolator.EASE_BOTH)));
                tl.setOnFinished(e -> saveRobotPosition());
                tl.play();
            } else {
                robot.relocate(p.robotX, p.robotY);
                saveRobotPosition();
            }
        }
        panel.resize(pw, ph);
        panel.relocate(p.panelX, p.panelY);
    }

    // ------------------------------------------------------------------ 纯几何定位算法

    /** 定位结果：对话框左上角与机器人最终位置。 */
    public static final class Placement {
        public final double panelX;
        public final double panelY;
        public final double robotX;
        public final double robotY;

        Placement(double panelX, double panelY, double robotX, double robotY) {
            this.panelX = panelX;
            this.panelY = panelY;
            this.robotX = robotX;
            this.robotY = robotY;
        }
    }

    /**
     * 计算对话框与机器人的最终位置。
     * 依次尝试从机器人左上、左下、右上、右下、左侧、右侧、上方、下方展开；
     * 若四周都放不下完整对话框，则按上/下/左/右可用空间最大的方向放置，并把机器人挪到对侧合适位置。
     *
     * @param areaX 可用区域左上角 X（软件可见区域内的安全边界）
     * @param areaW 可用区域宽
     */
    public static Placement place(double robotX, double robotY, double robotSize,
                                  double panelW, double panelH,
                                  double areaX, double areaY, double areaW, double areaH,
                                  double gap) {
        panelW = Math.min(panelW, areaW);
        panelH = Math.min(panelH, areaH);
        double maxX = areaX + areaW - panelW;
        double maxY = areaY + areaH - panelH;
        double S = robotSize;

        // 1~4：四个斜向（左上 → 左下 → 右上 → 右下）
        double px = robotX - gap - panelW;
        double py = robotY - gap - panelH;
        if (px >= areaX && py >= areaY) {
            return new Placement(px, py, robotX, robotY);
        }
        px = robotX - gap - panelW;
        py = robotY + S + gap;
        if (px >= areaX && py <= maxY) {
            return new Placement(px, py, robotX, robotY);
        }
        px = robotX + S + gap;
        py = robotY - gap - panelH;
        if (px <= maxX && py >= areaY) {
            return new Placement(px, py, robotX, robotY);
        }
        px = robotX + S + gap;
        py = robotY + S + gap;
        if (px <= maxX && py <= maxY) {
            return new Placement(px, py, robotX, robotY);
        }
        // 5~6：左右两侧（垂直方向居中并夹取）
        px = robotX - gap - panelW;
        py = clamp(robotY + S / 2 - panelH / 2, areaY, maxY);
        if (px >= areaX) {
            return new Placement(px, py, robotX, robotY);
        }
        px = robotX + S + gap;
        py = clamp(robotY + S / 2 - panelH / 2, areaY, maxY);
        if (px <= maxX) {
            return new Placement(px, py, robotX, robotY);
        }
        // 7~8：上下两侧（水平方向居中并夹取）
        py = robotY - gap - panelH;
        px = clamp(robotX + S / 2 - panelW / 2, areaX, maxX);
        if (py >= areaY) {
            return new Placement(px, py, robotX, robotY);
        }
        py = robotY + S + gap;
        px = clamp(robotX + S / 2 - panelW / 2, areaX, maxX);
        if (py <= maxY) {
            return new Placement(px, py, robotX, robotY);
        }

        // 9. 四周都放不下：选择可用空间最大的方向放置对话框，并把机器人挪到合适位置
        double above = robotY - areaY;
        double below = (areaY + areaH) - (robotY + S);
        double left = robotX - areaX;
        double right = (areaX + areaW) - (robotX + S);
        double edge = Math.max(6, gap);
        double nx = robotX;
        double ny = robotY;
        if (above >= below && above >= left && above >= right) {
            // 上方空间最大：对话框贴顶，机器人移到下方
            py = areaY;
            px = clamp(robotX + S / 2 - panelW / 2, areaX, maxX);
            nx = clamp(robotX, areaX, areaX + areaW - S);
            ny = areaY + areaH - S - edge;
        } else if (below >= left && below >= right) {
            // 下方空间最大：对话框贴底，机器人移到上方
            py = maxY;
            px = clamp(robotX + S / 2 - panelW / 2, areaX, maxX);
            nx = clamp(robotX, areaX, areaX + areaW - S);
            ny = areaY + edge;
        } else if (left >= right) {
            // 左侧空间最大：对话框贴左，机器人移到右侧
            px = areaX;
            py = clamp(robotY + S / 2 - panelH / 2, areaY, maxY);
            nx = areaX + areaW - S - edge;
            ny = clamp(robotY, areaY, areaY + areaH - S);
        } else {
            // 右侧空间最大：对话框贴右，机器人移到左侧
            px = maxX;
            py = clamp(robotY + S / 2 - panelH / 2, areaY, maxY);
            nx = areaX + edge;
            ny = clamp(robotY, areaY, areaY + areaH - S);
        }
        px = clamp(px, areaX, maxX);
        py = clamp(py, areaY, maxY);
        return new Placement(px, py, nx, ny);
    }

    private static double clamp(double v, double lo, double hi) {
        if (hi < lo) {
            return lo;
        }
        return Math.max(lo, Math.min(hi, v));
    }

    // ------------------------------------------------------------------ 对话逻辑

    private void send() {
        if (streaming) {
            return;
        }
        String q = input.getText() == null ? "" : input.getText().trim();
        if (q.isEmpty()) {
            return;
        }
        addUserBubble(q);
        input.clear();
        if (settings.agentToken == null || settings.agentToken.isBlank()) {
            addErrorBubble("尚未配置智能体 Token，请点击「设置 → 智能体」填写 Access Token 后再提问。", true);
            scrollToBottom();
            return;
        }

        streaming = true;
        final int mySeq = ++requestSeq;
        currentAiText.setLength(0);
        streamingBox = aiBubbleBox();
        streamingLabel = new Label("正在思考…");
        streamingLabel.getStyleClass().add("agent-typing");
        streamingLabel.setWrapText(true);
        streamingLabel.setMaxWidth(246);
        streamingBox.getChildren().add(streamingLabel);
        addRow(streamingBox, Pos.CENTER_LEFT);
        setBusy(true);
        scrollToBottom();

        currentCall = AgentClient.stream(settings, q, new AgentClient.Callback() {
            @Override
            public void onUpdate(String full) {
                if (mySeq != requestSeq) {
                    return;
                }
                currentAiText.setLength(0);
                currentAiText.append(full);
                if (streamingLabel != null) {
                    if (!streamingLabel.getStyleClass().contains("agent-text")) {
                        streamingLabel.getStyleClass().remove("agent-typing");
                        streamingLabel.getStyleClass().add("agent-text");
                    }
                    streamingLabel.setText(full);
                }
                scrollToBottom();
            }

            @Override
            public void onStatus(String status) {
                if (mySeq != requestSeq) {
                    return;
                }
                if (streamingLabel != null && currentAiText.length() == 0) {
                    streamingLabel.setText(status);
                }
            }

            @Override
            public void onDone(String full) {
                if (mySeq != requestSeq) {
                    return;
                }
                currentCall = null;
                finishStreaming(full, false);
            }

            @Override
            public void onError(String message) {
                if (mySeq != requestSeq) {
                    return;
                }
                currentCall = null;
                failStreaming(message);
            }
        });
    }

    private void cancelStreaming() {
        if (!streaming) {
            return;
        }
        requestSeq++;
        if (currentCall != null) {
            currentCall.cancel();
            currentCall = null;
        }
        finishStreaming(currentAiText.toString(), true);
    }

    private void finishStreaming(String full, boolean stopped) {
        streaming = false;
        setBusy(false);
        if (streamingBox != null) {
            streamingBox.getChildren().clear();
            if (full == null || full.isBlank()) {
                Label l = new Label(stopped ? "已停止生成。" : "（空回复）");
                l.getStyleClass().add("agent-typing");
                l.setWrapText(true);
                streamingBox.getChildren().add(l);
            } else {
                streamingBox.getChildren().addAll(formatContent(full));
                if (stopped) {
                    Label l = new Label("已停止生成");
                    l.getStyleClass().add("agent-typing");
                    streamingBox.getChildren().add(l);
                }
            }
        }
        streamingBox = null;
        streamingLabel = null;
        scrollToBottom();
    }

    private void failStreaming(String message) {
        streaming = false;
        setBusy(false);
        if (streamingBox != null) {
            if (currentAiText.length() == 0) {
                streamingBox.getStyleClass().add("agent-bubble-error");
                streamingBox.getChildren().setAll(errorLabel(message));
            } else {
                streamingBox.getChildren().setAll(formatContent(currentAiText.toString()));
                addErrorBubble(message, false);
            }
        }
        streamingBox = null;
        streamingLabel = null;
        scrollToBottom();
    }

    private void setBusy(boolean busy) {
        sendBtn.setText(busy ? "停止" : "发送");
        statusLabel.setText(busy ? "正在思考…" : "在线 · 可提问");
        if (busy) {
            if (!sendBtn.getStyleClass().contains("agent-send-stop")) {
                sendBtn.getStyleClass().add("agent-send-stop");
            }
        } else {
            sendBtn.getStyleClass().remove("agent-send-stop");
        }
    }

    // ------------------------------------------------------------------ 气泡与格式化

    private VBox aiBubbleBox() {
        VBox box = new VBox(6);
        box.getStyleClass().add("agent-bubble-ai");
        box.setMaxWidth(270);
        return box;
    }

    private void addUserBubble(String text) {
        Label bubble = new Label(text);
        bubble.getStyleClass().add("agent-bubble-user");
        bubble.setWrapText(true);
        bubble.setMaxWidth(248);
        HBox row = new HBox(bubble);
        row.setAlignment(Pos.CENTER_RIGHT);
        messages.getChildren().add(row);
        scrollToBottom();
    }

    private void addErrorBubble(String message, boolean withSettingsButton) {
        VBox box = aiBubbleBox();
        box.getStyleClass().add("agent-bubble-error");
        box.getChildren().add(errorLabel(message));
        if (withSettingsButton && onOpenSettings != null) {
            Button go = new Button("去设置填写 Token");
            go.getStyleClass().add("link-btn");
            go.setOnAction(e -> {
                closePanel();
                onOpenSettings.run();
            });
            box.getChildren().add(go);
        }
        addRow(box, Pos.CENTER_LEFT);
    }

    private static Label errorLabel(String message) {
        Label l = new Label("⚠ " + message);
        l.getStyleClass().addAll("agent-text", "agent-error-text");
        l.setWrapText(true);
        l.setMaxWidth(246);
        return l;
    }

    private void addRow(Node bubble, Pos pos) {
        HBox row = new HBox(bubble);
        row.setAlignment(pos);
        messages.getChildren().add(row);
    }

    /** 将回复文本渲染为气泡内容：普通文本 + ``` 代码块（等宽样式）。 */
    private List<Node> formatContent(String raw) {
        List<Node> nodes = new ArrayList<>();
        String[] parts = raw.split("```", -1);
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (i % 2 == 0) {
                String text = part.strip();
                if (!text.isEmpty()) {
                    Label l = new Label(text);
                    l.getStyleClass().add("agent-text");
                    l.setWrapText(true);
                    l.setMaxWidth(246);
                    nodes.add(l);
                }
            } else {
                String code = part;
                int nl = code.indexOf('\n');
                if (nl >= 0) {
                    String firstLine = code.substring(0, nl).trim();
                    if (firstLine.matches("[A-Za-z0-9_+#.\\-]{1,16}")) {
                        code = code.substring(nl + 1);
                    }
                }
                String body = code.strip();
                if (body.isEmpty()) {
                    continue;
                }
                Label l = new Label(body);
                l.getStyleClass().add("agent-code");
                l.setWrapText(true);
                l.setMaxWidth(246);
                nodes.add(l);
            }
        }
        if (nodes.isEmpty()) {
            Label l = new Label(raw);
            l.getStyleClass().add("agent-text");
            l.setWrapText(true);
            l.setMaxWidth(246);
            nodes.add(l);
        }
        return nodes;
    }

    private void scrollToBottom() {
        Platform.runLater(() -> {
            scroll.setVvalue(1.0);
            Platform.runLater(() -> scroll.setVvalue(1.0));
        });
    }
}
