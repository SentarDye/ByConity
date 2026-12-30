package com.byconity.assistant.ui;

import com.byconity.assistant.data.ContentRepository;
import com.byconity.assistant.model.AppSettings;
import com.byconity.assistant.model.SqlEntry;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/** P1 增强：随机自测（从已核对条目中抽题）。 */
public final class QuizDialog {

    private static final int TOTAL = 5;
    private static final String[] OPTION_KEYS = {"A", "B", "C", "D"};

    private final Stage dialog;
    private final List<SqlEntry> pool;
    private final Random random = new Random();
    private final List<Question> questions = new ArrayList<>();
    private final Consumer<String> onSelectEntry;

    private int index = 0;
    private int score = 0;

    private final Label stepLabel = new Label();
    private final Label scoreLabel = new Label();
    private final HBox progressTrack = new HBox(6);
    private final Label questionLabel = new Label();
    private final VBox optionsBox = new VBox(8);
    private final Label feedbackLabel = new Label();
    private final HBox actionRow = new HBox(8);

    public QuizDialog(Stage owner, ContentRepository repo, AppSettings settings, Consumer<String> onSelectEntry) {
        this.onSelectEntry = onSelectEntry;
        List<SqlEntry> verified = new ArrayList<>();
        for (SqlEntry e : repo.entries) {
            if (!e.isPending()) {
                verified.add(e);
            }
        }
        this.pool = verified;

        dialog = DialogSupport.createDialog(owner);

        StackPane root = DialogSupport.glassRoot(settings);
        VBox panel = new VBox(12);
        panel.setPrefWidth(536);
        panel.setPadding(new Insets(2, 12, 6, 12));
        root.getChildren().add(panel);

        Scene scene = new Scene(root, 600, 560);
        scene.setFill(javafx.scene.paint.Color.TRANSPARENT);
        scene.getStylesheets().add("/css/app.css");
        dialog.setScene(scene);

        buildQuestions();

        HBox bar = DialogSupport.titleBar(dialog, "随机自测", settings);

        stepLabel.getStyleClass().add("quiz-step");
        scoreLabel.getStyleClass().add("quiz-score-chip");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox meta = new HBox(8, stepLabel, sp, scoreLabel);
        meta.setAlignment(Pos.CENTER_LEFT);

        progressTrack.setAlignment(Pos.CENTER_LEFT);

        questionLabel.getStyleClass().add("quiz-question");
        questionLabel.setWrapText(true);
        VBox questionCard = new VBox(questionLabel);
        questionCard.getStyleClass().add("quiz-card");

        feedbackLabel.getStyleClass().add("quiz-feedback");
        feedbackLabel.setWrapText(true);
        feedbackLabel.setMaxWidth(Double.MAX_VALUE);
        feedbackLabel.setVisible(false);
        feedbackLabel.setManaged(false);

        actionRow.setAlignment(Pos.CENTER_RIGHT);

        Label note = new Label("自测仅覆盖「官方文档已核对」条目；待核对条目请查阅官方文档。");
        note.getStyleClass().add("settings-hint");
        note.setWrapText(true);

        panel.getChildren().addAll(bar, meta, progressTrack, questionCard, optionsBox,
                feedbackLabel, actionRow, note);

        render();
        DialogSupport.show(dialog, owner);
    }

    private void render() {
        optionsBox.getChildren().clear();
        actionRow.getChildren().clear();
        actionRow.setAlignment(Pos.CENTER_RIGHT);
        actionRow.setVisible(false);
        actionRow.setManaged(false);
        feedbackLabel.setVisible(false);
        feedbackLabel.setManaged(false);
        feedbackLabel.getStyleClass().removeAll("feedback-ok", "feedback-bad");
        scoreLabel.setVisible(true);
        scoreLabel.setManaged(true);
        buildProgress();

        if (questions.isEmpty()) {
            stepLabel.setText("无法开始");
            scoreLabel.setVisible(false);
            scoreLabel.setManaged(false);
            questionLabel.setText("题库中已核对条目不足，暂时无法生成自测。");
            Button close = new Button("关闭");
            close.getStyleClass().add("btn");
            close.setOnAction(e -> dialog.close());
            actionRow.getChildren().add(close);
            actionRow.setAlignment(Pos.CENTER);
            actionRow.setVisible(true);
            actionRow.setManaged(true);
            return;
        }
        if (index >= questions.size()) {
            renderResult();
            return;
        }

        Question q = questions.get(index);
        stepLabel.setText("第 " + (index + 1) + " / " + questions.size() + " 题");
        scoreLabel.setText("得分 " + score);
        questionLabel.setText("下列哪一项是「" + q.answer().title + "」对应的 SQL 关键字？");

        for (int i = 0; i < q.options().size(); i++) {
            SqlEntry candidate = q.options().get(i);
            Button b = optionButton(OPTION_KEYS[i], candidate);
            final int chosen = i;
            b.setOnAction(e -> answer(q, candidate, chosen));
            optionsBox.getChildren().add(b);
        }
    }

    private void renderResult() {
        int total = questions.size();
        stepLabel.setText("自测完成");
        scoreLabel.setText("得分 " + score + " / " + total);
        questionLabel.setText("本轮自测完成，下面是你的成绩");

        VBox resultCard = new VBox(6);
        resultCard.getStyleClass().add("quiz-result");
        resultCard.setAlignment(Pos.CENTER);
        resultCard.setPadding(new Insets(18, 12, 20, 12));

        Label big = new Label(score + " / " + total);
        big.getStyleClass().add("quiz-result-score");
        Label verdict = new Label(verdictText(score, total));
        verdict.getStyleClass().add("quiz-result-title");
        Label tip = new Label("答对 " + score + " 题，答错 " + (total - score) + " 题");
        tip.getStyleClass().add("settings-hint");
        resultCard.getChildren().addAll(big, verdict, tip);
        optionsBox.getChildren().add(resultCard);

        Button again = new Button("再来一组");
        again.getStyleClass().addAll("btn", "btn-primary");
        again.setOnAction(e -> {
            buildQuestions();
            index = 0;
            score = 0;
            render();
        });
        Button close = new Button("关闭");
        close.getStyleClass().add("btn");
        close.setOnAction(e -> dialog.close());
        actionRow.getChildren().addAll(close, again);
        actionRow.setAlignment(Pos.CENTER);
        actionRow.setVisible(true);
        actionRow.setManaged(true);
    }

    private void answer(Question q, SqlEntry candidate, int chosen) {
        boolean correct = candidate.id.equals(q.answer().id);
        if (correct) {
            score++;
        }
        scoreLabel.setText("得分 " + score);

        for (int i = 0; i < optionsBox.getChildren().size(); i++) {
            if (!(optionsBox.getChildren().get(i) instanceof Button b) || i >= q.options().size()) {
                continue;
            }
            SqlEntry opt = q.options().get(i);
            b.setMouseTransparent(true);
            b.setFocusTraversable(false);
            if (opt.id.equals(q.answer().id)) {
                b.getStyleClass().add("correct");
            } else if (i == chosen) {
                b.getStyleClass().add("wrong");
            } else {
                b.getStyleClass().add("dim");
            }
        }

        feedbackLabel.getStyleClass().add(correct ? "feedback-ok" : "feedback-bad");
        feedbackLabel.setText(correct
                ? "回答正确：" + q.answer().keyword + " 属于 " + q.answer().module + " 模块。"
                : "回答错误：正确答案是 " + q.answer().keyword + "（" + q.answer().module + " 模块）。");
        feedbackLabel.setVisible(true);
        feedbackLabel.setManaged(true);

        Button next = new Button(index + 1 >= questions.size() ? "查看结果" : "下一题");
        next.getStyleClass().addAll("btn", "btn-primary");
        next.setOnAction(e -> {
            index++;
            render();
        });
        actionRow.getChildren().setAll(next);
        actionRow.setAlignment(Pos.CENTER_RIGHT);
        actionRow.setVisible(true);
        actionRow.setManaged(true);
    }

    private Button optionButton(String key, SqlEntry candidate) {
        Label keyLabel = new Label(key);
        keyLabel.getStyleClass().add("quiz-option-key");
        keyLabel.setMinSize(26, 26);
        keyLabel.setMaxSize(26, 26);
        keyLabel.setPrefSize(26, 26);
        keyLabel.setAlignment(Pos.CENTER);

        Label kw = new Label(candidate.keyword);
        kw.getStyleClass().add("quiz-option-kw");
        Label meta = new Label(candidate.module + " 模块");
        meta.getStyleClass().add("quiz-option-meta");
        VBox text = new VBox(1, kw, meta);
        text.setAlignment(Pos.CENTER_LEFT);

        HBox box = new HBox(12, keyLabel, text);
        box.setAlignment(Pos.CENTER_LEFT);

        Button b = new Button();
        b.setGraphic(box);
        b.getStyleClass().add("quiz-option");
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setAlignment(Pos.CENTER_LEFT);
        return b;
    }

    private void buildProgress() {
        progressTrack.getChildren().clear();
        int total = questions.isEmpty() ? 1 : questions.size();
        for (int i = 0; i < total; i++) {
            Region seg = new Region();
            seg.getStyleClass().add("quiz-seg");
            if (index >= questions.size() || i < index) {
                seg.getStyleClass().add("done");
            } else if (i == index) {
                seg.getStyleClass().add("current");
            }
            seg.setPrefHeight(5);
            seg.setMinHeight(5);
            seg.setMaxHeight(5);
            seg.setMinWidth(0);
            HBox.setHgrow(seg, Priority.ALWAYS);
            progressTrack.getChildren().add(seg);
        }
    }

    private static String verdictText(int score, int total) {
        if (score == total) {
            return "全部答对，非常棒！";
        }
        if (score * 5 >= total * 3) {
            return "整体不错，再巩固一下易错点。";
        }
        return "建议回到详情区复习后再来一组。";
    }

    private void buildQuestions() {
        questions.clear();
        if (pool.size() < 4) {
            return;
        }
        List<SqlEntry> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, random);
        for (int i = 0; i < Math.min(TOTAL, shuffled.size()); i++) {
            SqlEntry answer = shuffled.get(i);
            List<SqlEntry> opts = new ArrayList<>();
            opts.add(answer);
            int guard = 0;
            while (opts.size() < 4 && guard++ < 200) {
                SqlEntry c = pool.get(random.nextInt(pool.size()));
                if (opts.stream().noneMatch(o -> o.id.equals(c.id)) && !c.keyword.equals(answer.keyword)) {
                    opts.add(c);
                }
            }
            Collections.shuffle(opts, random);
            questions.add(new Question(answer, opts));
        }
    }

    private record Question(SqlEntry answer, List<SqlEntry> options) {
    }
}
