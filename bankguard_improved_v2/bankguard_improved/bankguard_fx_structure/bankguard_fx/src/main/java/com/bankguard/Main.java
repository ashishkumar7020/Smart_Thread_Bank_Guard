package com.bankguard;

import com.bankguard.database.DatabaseMigration;
import com.bankguard.ui.LoginScreen;
import javafx.application.Application;
import javafx.stage.Stage;

public class Main extends Application {
    @Override
    public void start(Stage stage) {
        DatabaseMigration.runStartupMigrations();
        stage.setTitle("BankGuard AI - Banking Fraud Monitoring");
        stage.setMinWidth(1180);
        stage.setMinHeight(760);
        stage.setScene(new LoginScreen(stage).scene());
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
