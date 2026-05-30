package com.bankguard.ui;

import com.bankguard.service.AuthService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class RegisterScreen {
    private final Stage stage;
    private final AuthService auth = new AuthService();

    public RegisterScreen(Stage stage) {
        this.stage = stage;
    }

    public Scene scene() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("auth-bg");
        VBox form = new VBox(12);
        form.setMaxWidth(440);
        form.setPadding(new Insets(28));
        form.getStyleClass().add("auth-card");
        TextField name = new TextField(); name.setPromptText("Full name");
        TextField email = new TextField(); email.setPromptText("Email");
        TextField phone = new TextField(); phone.setPromptText("Phone");
        PasswordField pass = new PasswordField(); pass.setPromptText("Password");
        Label msg = UiKit.muted("Password: 8+ chars with upper, lower and number.");
        Button create = UiKit.primary("Create account");
        Hyperlink back = new Hyperlink("Back to login");
        create.setOnAction(e -> {
            create.setDisable(true);
            new Thread(() -> {
                try {
                    auth.register(name.getText(), email.getText(), phone.getText(), pass.getText());
                    Platform.runLater(() -> stage.setScene(new LoginScreen(stage).scene()));
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        msg.setText(ex.getMessage());
                        create.setDisable(false);
                    });
                }
            }, "bankguard-register").start();
        });
        back.setOnAction(e -> stage.setScene(new LoginScreen(stage).scene()));
        form.getChildren().addAll(UiKit.title("Open customer account"), name, email, phone, pass, msg, create, back);
        root.setCenter(new StackPane(form));
        return UiKit.scene(root);
    }
}
