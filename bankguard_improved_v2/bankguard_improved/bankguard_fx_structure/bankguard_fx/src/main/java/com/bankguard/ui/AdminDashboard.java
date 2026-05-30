package com.bankguard.ui;

import com.bankguard.model.Transaction;
import com.bankguard.model.User;
import com.bankguard.repository.AuditLogRepository;
import com.bankguard.repository.FraudAlertRepository;
import com.bankguard.repository.TransactionRepository;
import com.bankguard.security.SessionManager;
import com.bankguard.service.AdminService;
import com.bankguard.service.AuthService;
import com.bankguard.service.TransactionService;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.FileWriter;
import java.sql.SQLException;
import java.util.List;

public class AdminDashboard {
    private final Stage stage;
    private final User admin;
    private final TransactionService txService = new TransactionService();
    private final AdminService adminService = new AdminService();
    private final TableView<Transaction> txTable = txTable();
    private final TableView<User> userTable = userTable();
    private final TextArea logs = new TextArea();
    private final Label metrics = UiKit.badge("Loading metrics");

    public AdminDashboard(Stage stage, User admin) {
        this.stage = stage;
        this.admin = admin;
    }

    public Scene scene() {
        BorderPane root = new BorderPane();
        HBox top = new HBox(14);
        top.setPadding(new Insets(14, 20, 14, 20));
        top.getStyleClass().add("topbar");
        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        Button logout = UiKit.ghost("Logout");
        logout.setOnAction(e -> { new AuthService().logout(); stage.setScene(new LoginScreen(stage).scene()); });
        top.getChildren().addAll(UiKit.title("BankGuard Admin"), UiKit.muted(admin.getEmail()), spacer, metrics, logout);
        root.setTop(top);

        TabPane tabs = new TabPane(
                tab("Monitoring", monitoring()),
                tab("Users", users()),
                tab("AI Analytics", analytics()),
                tab("Logs", logs()),
                tab("Reports", reports())
        );
        root.setCenter(tabs);
        refresh();
        return UiKit.scene(root);
    }

    private VBox monitoring() {
        TextField search = new TextField(); search.setPromptText("Search transactions");
        CheckBox fraudOnly = new CheckBox("Fraud/high-risk only");
        Button refresh = UiKit.ghost("Refresh");
        refresh.setOnAction(e -> refreshTransactions(search.getText(), fraudOnly.isSelected()));
        search.textProperty().addListener((o, a, b) -> refreshTransactions(b, fraudOnly.isSelected()));
        fraudOnly.setOnAction(e -> refreshTransactions(search.getText(), fraudOnly.isSelected()));
        HBox filters = new HBox(10, search, fraudOnly, refresh);
        return UiKit.card(UiKit.title("Live Transaction Monitoring"), filters, txTable);
    }

    private VBox users() {
        TextField search = new TextField(); search.setPromptText("Search users");
        Button block = UiKit.ghost("Block / unblock selected");
        Button delete = UiKit.ghost("Delete selected");
        block.setOnAction(e -> selectedUser(user -> {
            try { adminService.blockUser(user.getId(), !user.isBlocked()); refreshUsers(search.getText()); }
            catch (SQLException ex) { alert(ex.getMessage()); }
        }));
        delete.setOnAction(e -> selectedUser(user -> {
            try { adminService.deleteUser(user.getId()); refreshUsers(search.getText()); }
            catch (SQLException ex) { alert(ex.getMessage()); }
        }));
        search.textProperty().addListener((o, a, b) -> refreshUsers(b));
        return UiKit.card(UiKit.title("User Management"), new HBox(10, search, block, delete), userTable);
    }

    private VBox analytics() {
        try {
            TransactionRepository.Stats s = txService.stats();
            return UiKit.card(UiKit.title("AI Analytics"),
                    new Label("Total transactions: " + s.total()),
                    new Label("Fraud predictions: " + s.fraud()),
                    new Label("Blocked transfers: " + s.blocked()),
                    new Label("Average AI confidence: " + String.format("%.1f", s.confidence()) + "%"),
                    UiKit.pie("Risk Distribution", s.fraud(), Math.max(0, s.total() - s.fraud()), "Fraud", "Other"));
        } catch (SQLException ex) {
            return UiKit.card(UiKit.title("AI Analytics"), new Label(ex.getMessage()));
        }
    }

    private VBox logs() {
        logs.setEditable(false);
        Button refresh = UiKit.ghost("Refresh logs");
        refresh.setOnAction(e -> refreshLogs());
        return UiKit.card(UiKit.title("Audit Logs"), refresh, logs);
    }

    private VBox reports() {
        Button exportCsv = UiKit.primary("Export transactions CSV");
        exportCsv.setOnAction(e -> exportCsv());
        return UiKit.card(UiKit.title("Reports"), exportCsv, UiKit.muted("CSV export is available. PDF can be generated from the exported report using office tools."));
    }

    private TableView<Transaction> txTable() {
        TableView<Transaction> t = new TableView<>();
        t.getColumns().add(col("Txn", "transactionId", 120));
        t.getColumns().add(col("Sender", "senderAccount", 140));
        t.getColumns().add(col("Receiver", "receiverAccount", 140));
        t.getColumns().add(col("Amount", "amount", 90));
        t.getColumns().add(col("AI", "aiPrediction", 90));
        t.getColumns().add(col("Risk", "riskLevel", 90));
        t.getColumns().add(col("Confidence", "aiConfidence", 95));
        t.getColumns().add(col("Status", "status", 90));
        t.setPrefHeight(520);
        return t;
    }

    private TableView<User> userTable() {
        TableView<User> t = new TableView<>();
        t.getColumns().add(col("Name", "fullName", 160));
        t.getColumns().add(col("Email", "email", 190));
        t.getColumns().add(col("Phone", "phone", 120));
        t.getColumns().add(col("Account", "accountNumber", 150));
        t.getColumns().add(col("Balance", "balance", 110));
        t.getColumns().add(col("Blocked", "blocked", 80));
        t.setPrefHeight(520);
        return t;
    }

    private <T> TableColumn<T, ?> col(String title, String prop, int width) {
        TableColumn<T, Object> c = new TableColumn<>(title);
        c.setCellValueFactory(new PropertyValueFactory<>(prop));
        c.setPrefWidth(width);
        return c;
    }

    private Tab tab(String title, javafx.scene.Node content) {
        Tab tab = new Tab(title, content);
        tab.setClosable(false);
        return tab;
    }

    private void refresh() {
        refreshTransactions("", false);
        refreshUsers("");
        refreshLogs();
        try {
            TransactionRepository.Stats s = txService.stats();
            metrics.setText("Tx " + s.total() + " | Fraud " + s.fraud() + " | AI " + String.format("%.0f", s.confidence()) + "%");
        } catch (SQLException ignored) {}
    }

    private void refreshTransactions(String filter, boolean fraudOnly) {
        try { txTable.setItems(FXCollections.observableArrayList(txService.allTransactions(filter, fraudOnly))); }
        catch (SQLException ex) { alert(ex.getMessage()); }
    }

    private void refreshUsers(String filter) {
        try { userTable.setItems(FXCollections.observableArrayList(adminService.users().searchCustomers(filter))); }
        catch (SQLException ex) { alert(ex.getMessage()); }
    }

    private void refreshLogs() {
        try {
            StringBuilder sb = new StringBuilder();
            for (AuditLogRepository.AuditItem item : adminService.audit().recent()) {
                sb.append(item.timestamp()).append(" | user ").append(item.userId()).append(" | ").append(item.action()).append('\n');
            }
            for (FraudAlertRepository.AlertItem item : adminService.alerts().recent()) {
                sb.append(item.createdAt()).append(" | ALERT ").append(item.severity()).append(" | ").append(item.transactionId()).append(" | ").append(item.message()).append('\n');
            }
            logs.setText(sb.toString());
        } catch (SQLException ex) { logs.setText(ex.getMessage()); }
    }

    private void selectedUser(java.util.function.Consumer<User> action) {
        User selected = userTable.getSelectionModel().getSelectedItem();
        if (selected == null) alert("Select a customer first."); else action.accept(selected);
    }

    private void exportCsv() {
        try {
            FileChooser chooser = new FileChooser();
            chooser.setInitialFileName("bankguard-transactions.csv");
            File file = chooser.showSaveDialog(stage);
            if (file == null) return;
            List<Transaction> rows = txService.allTransactions("", false);
            try (FileWriter w = new FileWriter(file)) {
                w.write("transaction_id,sender,receiver,amount,ai_prediction,confidence,risk_level,status,reason\n");
                for (Transaction t : rows) {
                    w.write("%s,%s,%s,%s,%s,%d,%s,%s,\"%s\"%n".formatted(t.getTransactionId(), t.getSenderAccount(), t.getReceiverAccount(), t.getAmount(), t.getAiPrediction(), t.getAiConfidence(), t.getRiskLevel(), t.getStatus(), t.getAiReason().replace("\"", "'")));
                }
            }
        } catch (Exception ex) { alert(ex.getMessage()); }
    }

    private void alert(String message) {
        new Alert(Alert.AlertType.INFORMATION, message).showAndWait();
    }
}
