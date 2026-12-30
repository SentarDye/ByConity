package com.byconity.assistant.ui;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/** 非阻塞式轻量提示气泡，不弹系统对话框、不弹命令行。 */
public final class Toast {

    private Toast() {
    }

    public static void show(Parent owner, String message) {
        if (!(owner.getScene() != null && owner.getScene().getRoot() instanceof StackPane)) {
            return;
        }
        StackPane root = (StackPane) owner.getScene().getRoot();
        Label label = new Label(message);
        label.getStyleClass().add("toast");
        label.setMouseTransparent(true);
        StackPane.setAlignment(label, Pos.BOTTOM_CENTER);
        StackPane.setMargin(label, new javafx.geometry.Insets(0, 0, 52, 0));
        root.getChildren().add(label);

        FadeTransition fadeIn = new FadeTransition(Duration.millis(160), label);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        PauseTransition pause = new PauseTransition(Duration.seconds(1.8));
        FadeTransition fadeOut = new FadeTransition(Duration.millis(260), label);
        fadeOut.setFromValue(1);
        fadeOut.setToValue(0);
        fadeOut.setOnFinished(e -> root.getChildren().remove(label));
        new javafx.animation.SequentialTransition(fadeIn, pause, fadeOut).play();
    }
}
