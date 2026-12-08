package application;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.rv.week12.model.Account;
import com.rv.week12.model.BankTransaction;
import com.rv.week12.service.AtmService;

import javafx.application.Application;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class Main extends Application {

    private final AtmService service = new AtmService();
    private final ExecutorService bgExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "atm-bg-worker");
        t.setDaemon(true);
        return t;
    });

    private Stage stage;
    private Account account;
    private Label status;

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        stage.setTitle("Campus Bank ATM Simulator");
        showLogin();
        stage.show();
    }

    @Override
    public void stop() {
        bgExecutor.shutdownNow();
    }

    private void showLogin() {
        TextField accountField = new TextField();
        accountField.setPromptText("Account Number");

        PasswordField pinField = new PasswordField();
        pinField.setPromptText("PIN");

        Button loginBtn = new Button("Login");
        ProgressIndicator progress = new ProgressIndicator();
        progress.setVisible(false);
        progress.setPrefSize(20, 20);

        status = new Label("Enter your account number and PIN.");

        loginBtn.setOnAction(e -> {
            String acctNum = accountField.getText() == null ? "" : accountField.getText().trim();
            String pin = pinField.getText() == null ? "" : pinField.getText();

            if (acctNum.isEmpty() || pin.isEmpty()) {
                status.setText("Please enter both account number and PIN.");
                return;
            }

            loginBtn.setDisable(true);
            progress.setVisible(true);
            status.setText("Processing...");

            Task<Account> task = new Task<>() {
                @Override
                protected Account call() throws Exception {
                    return service.login(acctNum, pin);
                }
            };

            task.setOnSucceeded(ev -> {
                loginBtn.setDisable(false);
                progress.setVisible(false);
                Account loggedIn = task.getValue();
                if (loggedIn == null) {
                    status.setText("Invalid account number or PIN.");
                } else {
                    account = loggedIn;
                    pinField.clear();
                    showDashboard();
                }
            });

            task.setOnFailed(ev -> {
                loginBtn.setDisable(false);
                progress.setVisible(false);
                status.setText(error(task.getException()));
            });

            runTask(task);
        });

        HBox actionRow = new HBox(10, loginBtn, progress);
        VBox root = new VBox(10,
                new Label("Campus Bank ATM Login"),
                new Label("Account Number:"),
                accountField,
                new Label("PIN:"),
                pinField,
                actionRow,
                status);
        root.setPadding(new Insets(16));
        stage.setScene(new Scene(root, 380, 270));
    }

    private void showDashboard() {
        Label customerLabel = new Label("Customer: " + account.getCustomerName());
        Label acctLabel = new Label("Account: " + maskAccountNumber(account.getAccountNumber()));
        Label balanceLabel = new Label();
        updateBalance(balanceLabel);

        TextField amountField = new TextField();
        amountField.setPromptText("Amount (e.g. 50.00)");

        Button depBtn = new Button("Deposit");
        Button wdBtn = new Button("Withdraw");
        Button refBtn = new Button("Refresh Balance");
        Button histBtn = new Button("Transaction History");
        Button logoutBtn = new Button("Logout");

        ProgressIndicator progress = new ProgressIndicator();
        progress.setVisible(false);
        progress.setPrefSize(20, 20);

        status = new Label("Ready.");

        TableView<BankTransaction> historyTable = createHistoryTable();

        depBtn.setOnAction(e ->
                moneyOperation(amountField, true, depBtn, wdBtn, refBtn, histBtn, balanceLabel, historyTable, progress));
        wdBtn.setOnAction(e ->
                moneyOperation(amountField, false, depBtn, wdBtn, refBtn, histBtn, balanceLabel, historyTable, progress));
        refBtn.setOnAction(e ->
                refreshBalance(balanceLabel, refBtn, progress));
        histBtn.setOnAction(e ->
                loadHistory(historyTable, histBtn, progress));
        logoutBtn.setOnAction(e -> {
            account = null;
            showLogin();
        });

        HBox amountButtons = new HBox(10, depBtn, wdBtn, progress);
        HBox utilityButtons = new HBox(10, refBtn, histBtn, logoutBtn);

        VBox root = new VBox(10,
                customerLabel,
                acctLabel,
                balanceLabel,
                new Label("Amount:"),
                amountField,
                amountButtons,
                utilityButtons,
                status,
                new Label("Recent Transactions:"),
                historyTable);
        root.setPadding(new Insets(16));
        stage.setScene(new Scene(root, 640, 520));

        loadHistory(historyTable, histBtn, progress);
    }

    private TableView<BankTransaction> createHistoryTable() {
        TableView<BankTransaction> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<BankTransaction, Long> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getTransactionId()));

        TableColumn<BankTransaction, String> timeCol = new TableColumn<>("Date / Time");
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getTransactionTime() == null
                        ? ""
                        : c.getValue().getTransactionTime().format(TIME_FMT)));

        TableColumn<BankTransaction, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTransactionType()));

        TableColumn<BankTransaction, BigDecimal> amtCol = new TableColumn<>("Amount");
        amtCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAmount()));

        TableColumn<BankTransaction, BigDecimal> balCol = new TableColumn<>("Balance After");
        balCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getBalanceAfter()));

        table.getColumns().addAll(idCol, timeCol, typeCol, amtCol, balCol);
        return table;
    }

    private void moneyOperation(TextField field, boolean isDeposit, Button dep, Button wd,
                                Button ref, Button hist, Label balanceLabel,
                                TableView<BankTransaction> table, ProgressIndicator progress) {
        BigDecimal parsed;
        try {
            String raw = field.getText() == null ? "" : field.getText().trim();
            if (raw.isEmpty()) {
                status.setText("Enter a valid positive amount with up to 2 decimal places.");
                return;
            }
            parsed = new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            status.setText("Invalid amount format. Enter a number like 25.00.");
            return;
        }

        final BigDecimal amount = parsed;
        setBusy(true, dep, wd, ref, hist, progress);

        Task<Account> task = new Task<>() {
            @Override
            protected Account call() throws Exception {
                return isDeposit
                        ? service.deposit(account.getAccountId(), amount)
                        : service.withdraw(account.getAccountId(), amount);
            }
        };

        task.setOnSucceeded(ev -> {
            setBusy(false, dep, wd, ref, hist, progress);
            account = task.getValue();
            updateBalance(balanceLabel);
            field.clear();
            status.setText("Successful: " + (isDeposit ? "Deposit" : "Withdrawal") + " completed.");
            loadHistory(table, hist, progress);
        });

        task.setOnFailed(ev -> {
            setBusy(false, dep, wd, ref, hist, progress);
            status.setText("Failed: " + error(task.getException()));
        });

        runTask(task);
    }

    private void refreshBalance(Label balance, Button button, ProgressIndicator progress) {
        button.setDisable(true);
        progress.setVisible(true);
        status.setText("Processing...");

        Task<Account> task = new Task<>() {
            @Override
            protected Account call() throws Exception {
                return service.getAccount(account.getAccountId());
            }
        };

        task.setOnSucceeded(ev -> {
            button.setDisable(false);
            progress.setVisible(false);
            if (task.getValue() != null) {
                account = task.getValue();
                updateBalance(balance);
                status.setText("Successful: Balance refreshed.");
            } else {
                status.setText("Failed: Account not found.");
            }
        });

        task.setOnFailed(ev -> {
            button.setDisable(false);
            progress.setVisible(false);
            status.setText("Failed: " + error(task.getException()));
        });

        runTask(task);
    }

    private void loadHistory(TableView<BankTransaction> table, Button button, ProgressIndicator progress) {
        button.setDisable(true);
        progress.setVisible(true);
        status.setText("Processing...");

        Task<List<BankTransaction>> task = new Task<>() {
            @Override
            protected List<BankTransaction> call() throws Exception {
                return service.getRecentTransactions(account.getAccountId());
            }
        };

        task.setOnSucceeded(ev -> {
            button.setDisable(false);
            progress.setVisible(false);
            table.setItems(FXCollections.observableArrayList(task.getValue()));
            status.setText("Ready.");
        });

        task.setOnFailed(ev -> {
            button.setDisable(false);
            progress.setVisible(false);
            status.setText("Failed: " + error(task.getException()));
        });

        runTask(task);
    }

    private void setBusy(boolean busy, Button dep, Button wd, Button ref, Button hist,
                         ProgressIndicator progress) {
        dep.setDisable(busy);
        wd.setDisable(busy);
        ref.setDisable(busy);
        hist.setDisable(busy);
        progress.setVisible(busy);
        if (busy) {
            status.setText("Processing...");
        }
    }

    private void updateBalance(Label label) {
        BigDecimal bal = account.getBalance();
        label.setText("Current Balance: $" + (bal == null ? "0.00" : bal.setScale(2).toPlainString()));
    }

    private void runTask(Task<?> task) {
        bgExecutor.execute(task);
    }

    private String error(Throwable t) {
        Throwable cause = (t != null && t.getCause() != null) ? t.getCause() : t;
        if (cause == null || cause.getMessage() == null || cause.getMessage().isBlank()) {
            return "Unable to complete request. Check database connection and input.";
        }
        return cause.getMessage();
    }

    private String maskAccountNumber(String acct) {
        if (acct == null || acct.length() <= 4) {
            return acct == null ? "" : acct;
        }
        return "****" + acct.substring(acct.length() - 4);
    }

    public static void main(String[] args) {
        launch(args);
    }
}