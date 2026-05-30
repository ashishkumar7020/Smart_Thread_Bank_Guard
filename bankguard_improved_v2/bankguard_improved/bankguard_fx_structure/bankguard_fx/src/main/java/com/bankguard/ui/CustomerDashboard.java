package com.bankguard.ui;

import com.bankguard.model.Transaction;
import com.bankguard.model.User;
import com.bankguard.repository.FraudAlertRepository;
import com.bankguard.repository.UserRepository;
import com.bankguard.security.SessionManager;
import com.bankguard.service.AuthService;
import com.bankguard.service.TransactionService;
import javafx.application.Platform;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.sql.SQLException;

public class CustomerDashboard {
    private final Stage stage;
    private final User user;
    private final TransactionService transactions = new TransactionService();
    private final UserRepository users = new UserRepository();
    private final FraudAlertRepository alerts = new FraudAlertRepository();
    private final TableView<Transaction> table = table();
    private final Label balance = UiKit.badge("Balance --");
    private final Label aiStatus = UiKit.muted("AI analysis results appear here.");
    private final Label fraudScore = UiKit.badge("Risk Score --");
    private final Label fraudStatus = UiKit.badge("Classification --");
    private final TextArea aiReason = new TextArea("Reasons will appear after analysis.");
    private final TextArea recentAlerts = new TextArea();
    private final StackPane screen = new StackPane();
    private VBox alertPopup;

    public CustomerDashboard(Stage stage, User user) {
        this.stage = stage;
        this.user = user;
    }

    public Scene scene() {
        BorderPane root = shell("Customer Console");
        TabPane tabs = new TabPane();
        tabs.getTabs().add(tab("Overview", overview()));
        tabs.getTabs().add(tab("Transactions", transactionsView()));
        tabs.getTabs().add(tab("AI Fraud Analysis", aiView()));
        tabs.getTabs().add(tab("Analytics", analytics()));
        tabs.getTabs().add(tab("Settings", settings()));
        root.setCenter(tabs);
        screen.getChildren().setAll(root);
        StackPane.setAlignment(root, Pos.CENTER);
        refresh();
        return UiKit.scene(screen);
    }

    private BorderPane shell(String title) {
        BorderPane root = new BorderPane();
        HBox top = new HBox(14);
        top.setPadding(new Insets(14, 20, 14, 20));
        top.getStyleClass().add("topbar");
        Label name = UiKit.title(title);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button logout = UiKit.ghost("Logout");
        logout.setOnAction(e -> { new AuthService().logout(); stage.setScene(new LoginScreen(stage).scene()); });
        top.getChildren().addAll(name, UiKit.muted(user.getFullName() + " | " + user.getAccountNumber()), spacer, balance, logout);
        root.setTop(top);
        return root;
    }

    private VBox overview() {
        VBox box = new VBox(16);
        box.setPadding(new Insets(18));
        box.getChildren().addAll(
                UiKit.card(UiKit.title("Account Overview"), new Label(user.getFullName()), new Label(user.getEmail()), new Label(user.getAccountNumber()), balance),
                UiKit.card(UiKit.title("Recent Activity"), table)
        );
        return box;
    }

    private SplitPane transactionsView() {
        TextField receiver = new TextField("ACC1000000001"); receiver.setPromptText("Receiver account");
        TextField amount = new TextField(); amount.setPromptText("Amount");
        TextField device = new TextField("Samsung Galaxy S24"); device.setPromptText("Device");
        TextField location = new TextField("Mumbai, Maharashtra"); location.setPromptText("Location");
        TextArea message = new TextArea("Customer initiated transfer"); message.setPromptText("Message"); message.setPrefRowCount(3);
        CheckBox deviceChanged = new CheckBox("Device changed");
        Button send = UiKit.primary("Send money with AI check");
        ProgressIndicator spinner = new ProgressIndicator(); spinner.setVisible(false); spinner.setMaxSize(34, 34);
        send.setOnAction(e -> {
            try {
                Transaction t = new Transaction();
                t.setSenderAccount(user.getAccountNumber());
                t.setReceiverAccount(receiver.getText().trim());
                t.setAmount(new BigDecimal(amount.getText().trim()));
                t.setDeviceInfo(device.getText());
                t.setLocation(location.getText());
                t.setMessage(message.getText());
                t.setDeviceChanged(deviceChanged.isSelected());
                send.setDisable(true); spinner.setVisible(true);
                aiStatus.setText("Calling configured AI API and processing the transfer...");
                transactions.sendMoney(t).whenComplete((done, ex) -> Platform.runLater(() -> {
                    send.setDisable(false); spinner.setVisible(false);
                    aiStatus.setText(ex == null
                            ? formatAiResult(done)
                            : friendlyError(ex));
                    refresh();
                    if (ex == null) showFraudPopup(done);
                }));
            } catch (Exception ex) {
                aiStatus.setText(friendlyError(ex));
            }
        });
        TextField search = new TextField(); search.setPromptText("Search history");
        search.textProperty().addListener((o, a, b) -> refresh(search.getText()));
        VBox form = UiKit.card(UiKit.title("Transfer"), receiver, amount, device, location, message, deviceChanged, send, spinner, aiStatus);
        VBox history = UiKit.card(UiKit.title("Transfer History"), search, table);
        SplitPane split = new SplitPane(form, history);
        split.setDividerPositions(0.34);
        return split;
    }

    private VBox aiView() {
        aiReason.setEditable(false);
        aiReason.setWrapText(true);
        aiReason.setPrefRowCount(5);
        recentAlerts.setEditable(false);
        recentAlerts.setWrapText(true);
        recentAlerts.setPrefRowCount(7);
        VBox panel = UiKit.card(
                UiKit.title("AI Fraud Analysis"),
                new HBox(10, fraudScore, fraudStatus),
                aiStatus,
                UiKit.muted("Reasons"),
                aiReason,
                UiKit.title("Recent Alerts"),
                recentAlerts
        );
        panel.getStyleClass().add("fraud-panel");
        return panel;
    }

    private VBox analytics() {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setTitle("Spending and Risk");
        XYChart.Series<String, Number> s = new XYChart.Series<>();
        s.setName("Transactions");
        try {
            for (Transaction t : transactions.customerTransactions(user.getAccountNumber(), "")) {
                s.getData().add(new XYChart.Data<>(t.getTransactionId(), t.getAmount()));
                if (s.getData().size() >= 8) break;
            }
        } catch (SQLException ignored) {}
        chart.getData().add(s);
        return UiKit.card(UiKit.title("Analytics"), chart);
    }

    private VBox settings() {
        TextField name = new TextField(user.getFullName());
        TextField phone = new TextField(user.getPhone());
        PasswordField pass = new PasswordField(); pass.setPromptText("New password");
        Label msg = UiKit.muted("");
        Button save = UiKit.primary("Update profile");
        save.setOnAction(e -> {
            try {
                users.updateProfile(user.getId(), name.getText(), phone.getText());
                if (!pass.getText().isBlank()) users.changePassword(user.getId(), com.bankguard.security.SecurityUtil.hash(pass.getText()));
                msg.setText("Profile updated.");
            } catch (Exception ex) { msg.setText(ex.getMessage()); }
        });
        return UiKit.card(UiKit.title("Settings"), name, phone, pass, save, msg);
    }

    private TableView<Transaction> table() {
        TableView<Transaction> t = new TableView<>();
        t.getColumns().add(col("Txn", "transactionId", 130));
        t.getColumns().add(col("Receiver", "receiverAccount", 145));
        t.getColumns().add(col("Amount", "amount", 95));
        t.getColumns().add(col("Class", "fraudClassification", 105));
        t.getColumns().add(col("Score", "riskScore", 75));
        t.getColumns().add(col("Risk", "riskLevel", 95));
        t.getColumns().add(col("Status", "status", 95));
        t.setPrefHeight(360);
        return t;
    }

    private TableColumn<Transaction, ?> col(String title, String prop, int width) {
        TableColumn<Transaction, Object> c = new TableColumn<>(title);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setPrefWidth(width);
        return c;
    }

    private Tab tab(String name, javafx.scene.Node node) {
        Tab tab = new Tab(name, node);
        tab.setClosable(false);
        return tab;
    }

    private void refresh() { refresh(""); }
    private void refresh(String filter) {
        try {
            users.findByAccount(user.getAccountNumber()).ifPresent(u -> balance.setText("Balance Rs " + u.getBalance()));
            var rows = transactions.customerTransactions(user.getAccountNumber(), filter);
            table.setItems(FXCollections.observableArrayList(rows));
            updateFraudPanel(rows);
        } catch (SQLException ex) {
            aiStatus.setText("Database unavailable: " + ex.getMessage());
        }
    }

    private void updateFraudPanel(java.util.List<Transaction> rows) throws SQLException {
        if (!rows.isEmpty()) {
            Transaction latest = rows.get(0);
            fraudScore.setText("Risk Score " + latest.getRiskScore() + "%");
            fraudStatus.setText(latest.getFraudClassification());
            fraudStatus.getStyleClass().removeAll("status-genuine", "status-suspicious", "status-high", "status-blocked");
            fraudStatus.getStyleClass().add(statusStyle(latest.getFraudClassification()));
            aiReason.setText(formatReasons(latest.getAiReason()));
        }
        StringBuilder sb = new StringBuilder();
        for (FraudAlertRepository.AlertItem item : alerts.recentForAccount(user.getAccountNumber())) {
            sb.append(item.createdAt()).append("  |  ")
                    .append(item.severity()).append("  |  ")
                    .append(item.transactionId()).append('\n')
                    .append("   ").append(item.message()).append("\n\n");
        }
        recentAlerts.setText(sb.isEmpty() ? "No alerts yet." : sb.toString());
    }

    private String formatReasons(String raw) {
        if (raw == null || raw.isBlank()) return "No AI reason recorded yet.";
        StringBuilder sb = new StringBuilder();
        for (String part : raw.split(";|\\|")) {
            String reason = part.trim();
            if (!reason.isBlank()) sb.append("- ").append(reason).append('\n');
        }
        return sb.toString().trim();
    }

    private String statusStyle(String classification) {
        return switch (classification) {
            case "BLOCKED" -> "status-blocked";
            case "HIGH_RISK" -> "status-high";
            case "SUSPICIOUS" -> "status-suspicious";
            default -> "status-genuine";
        };
    }

    private void showFraudPopup(Transaction t) {
        if (alertPopup != null) {
            screen.getChildren().remove(alertPopup);
        }

        String classification = t.getFraudClassification();
        Label heading = new Label(popupTitle(classification));
        heading.getStyleClass().add("popup-title");
        Label score = new Label("Risk Score: " + t.getRiskScore() + "%");
        Label status = new Label("Status: " + classification + " | " + t.getStatus());
        Label reasonTitle = UiKit.muted("Reason");
        Label reason = new Label(shortReason(t.getAiReason()));
        reason.setWrapText(true);

        alertPopup = new VBox(7, heading, score, status, reasonTitle, reason);
        alertPopup.getStyleClass().addAll("fraud-popup", popupStyle(classification));
        alertPopup.setMaxWidth(390);
        alertPopup.setOpacity(0);
        alertPopup.setTranslateY(-18);

        screen.getChildren().add(alertPopup);
        StackPane.setAlignment(alertPopup, Pos.TOP_RIGHT);
        StackPane.setMargin(alertPopup, new Insets(86, 24, 0, 0));

        FadeTransition fadeIn = new FadeTransition(Duration.millis(220), alertPopup);
        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        TranslateTransition slideIn = new TranslateTransition(Duration.millis(220), alertPopup);
        slideIn.setFromY(-18);
        slideIn.setToY(0);

        PauseTransition hold = new PauseTransition(Duration.seconds(5));
        FadeTransition fadeOut = new FadeTransition(Duration.millis(450), alertPopup);
        fadeOut.setFromValue(1);
        fadeOut.setToValue(0);
        hold.setOnFinished(e -> fadeOut.play());
        fadeOut.setOnFinished(e -> screen.getChildren().remove(alertPopup));

        fadeIn.play();
        slideIn.play();
        hold.play();
    }

    private String popupTitle(String classification) {
        return switch (classification) {
            case "BLOCKED" -> "HIGH RISK TRANSACTION";
            case "HIGH_RISK" -> "HIGH RISK TRANSACTION";
            case "SUSPICIOUS" -> "SUSPICIOUS ACTIVITY";
            default -> "SAFE TRANSACTION";
        };
    }

    private String popupStyle(String classification) {
        return switch (classification) {
            case "BLOCKED", "HIGH_RISK" -> "popup-red";
            case "SUSPICIOUS" -> "popup-yellow";
            default -> "popup-green";
        };
    }

    private String shortReason(String raw) {
        if (raw == null || raw.isBlank()) return "Transaction checked successfully.";
        String first = raw.split(";|\\|")[0].trim();
        if (first.length() <= 130) return first;
        return first.substring(0, 127) + "...";
    }

    private String friendlyError(Throwable ex) {
        Throwable cur = ex;
        while (cur.getCause() != null) cur = cur.getCause();
        String message = cur.getMessage() == null ? ex.getMessage() : cur.getMessage();
        if (message == null || message.isBlank()) return "Transaction failed. Please check the details and try again.";
        if (message.contains("foreign key constraint") || message.contains("fk_tx_receiver")) {
            return "Receiver account not found. Use an existing customer account such as ACC1000000001.";
        }
        return message.replace("java.lang.RuntimeException: ", "").replace("java.sql.SQLException: ", "");
    }

    private String formatAiResult(Transaction t) {
        StringBuilder sb = new StringBuilder();
        if ("REVIEW".equals(t.getAiPrediction()) && t.getAiConfidence() == 0) {
            sb.append("AI review pending\n");
            sb.append("Reason: ").append(t.getAiReason()).append('\n');
            sb.append("Action: Add API key in db.properties and restart the app for live AI fraud prediction.");
            return sb.toString();
        }
        sb.append("Prediction: ").append(t.getAiPrediction()).append('\n');
        sb.append("Classification: ").append(t.getFraudClassification()).append('\n');
        sb.append("Risk score: ").append(t.getRiskScore()).append("%\n");
        sb.append("Risk level: ").append(t.getRiskLevel()).append('\n');
        sb.append("AI confidence: ").append(t.getAiConfidence()).append("%\n");
        sb.append("Status: ").append(t.getStatus()).append('\n');
        sb.append("Reason: ").append(t.getAiReason());
        return sb.toString();
    }
}
