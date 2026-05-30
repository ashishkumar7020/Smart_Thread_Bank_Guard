package com.bankguard.ui;

import com.bankguard.model.User;
import com.bankguard.service.AuthService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public class LoginScreen {
    private final Stage stage;
    private final AuthService auth = new AuthService();

    public LoginScreen(Stage stage) {
        this.stage = stage;
    }

    public Scene scene() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("auth-bg");
        VBox form = new VBox(14);
        form.setMaxWidth(420);
        form.setPadding(new Insets(28));
        form.getStyleClass().add("auth-card");

        Label title = UiKit.title("BankGuard AI");
        Label sub = UiKit.muted("Secure banking fraud monitoring");
        TextField email = new TextField("admin@bankguard.com");
        email.setPromptText("Email");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        password.setText("admin123");
        Label msg = UiKit.muted("Use sample credentials after running schema.sql");
        Button login = UiKit.primary("Sign in");
        Hyperlink register = new Hyperlink("Create customer account");

        login.setOnAction(e -> {
            login.setDisable(true);
            msg.setText("Signing in...");
            new Thread(() -> {
                try {
                    User user = auth.login(email.getText(), password.getText());
                    Platform.runLater(() -> stage.setScene(user.getRole() == User.Role.ADMIN
                            ? new AdminDashboard(stage, user).scene()
                            : new CustomerDashboard(stage, user).scene()));
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        msg.setText(ex.getMessage());
                        login.setDisable(false);
                    });
                }
            }, "bankguard-login").start();
        });
        register.setOnAction(e -> stage.setScene(new RegisterScreen(stage).scene()));
        form.getChildren().addAll(title, sub, email, password, msg, login, register);
        StackPane center = new StackPane(form);
        center.setPadding(new Insets(40));
        root.setCenter(center);
        StackPane.setAlignment(form, Pos.CENTER);
        return UiKit.scene(root);
    }
}
