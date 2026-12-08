package com.rv.week12.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import com.rv.week12.dao.AccountDao;
import com.rv.week12.dao.DatabaseConnection;
import com.rv.week12.dao.TransactionDao;
import com.rv.week12.model.Account;
import com.rv.week12.model.BankTransaction;

public class AtmService {

    private final AccountDao accounts = new AccountDao();
    private final TransactionDao transactions = new TransactionDao();

    public Account login(String number, String pin) throws SQLException {
        return accounts.findByCredentials(number, pin);
    }

    public Account getAccount(int id) throws SQLException {
        return accounts.findById(id);
    }

    public List<BankTransaction> getRecentTransactions(int id) throws SQLException {
        return transactions.findRecentByAccountId(id, 50);
    }

    public Account deposit(int id, BigDecimal amount) throws SQLException {
        BigDecimal normalized = validateAndNormalize(amount);
        return process(id, normalized, "DEPOSIT");
    }

    public Account withdraw(int id, BigDecimal amount) throws SQLException {
        BigDecimal normalized = validateAndNormalize(amount);
        return process(id, normalized, "WITHDRAWAL");
    }

    private Account process(int id, BigDecimal amount, String type) throws SQLException {
        String lockSql = "SELECT account_id, account_number, customer_name, balance "
                + "FROM accounts WHERE account_id = ? FOR UPDATE";
        String updateSql = "UPDATE accounts SET balance = ? WHERE account_id = ?";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int accountId;
                String accountNumber;
                String customerName;
                BigDecimal currentBalance;

                try (PreparedStatement lockPs = conn.prepareStatement(lockSql)) {
                    lockPs.setInt(1, id);
                    try (ResultSet rs = lockPs.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Account not found.");
                        }
                        accountId = rs.getInt("account_id");
                        accountNumber = rs.getString("account_number");
                        customerName = rs.getString("customer_name");
                        currentBalance = rs.getBigDecimal("balance").setScale(2, RoundingMode.HALF_UP);
                    }
                }

                BigDecimal updatedBalance;
                if ("DEPOSIT".equals(type)) {
                    updatedBalance = currentBalance.add(amount).setScale(2, RoundingMode.HALF_UP);
                } else if ("WITHDRAWAL".equals(type)) {
                    if (currentBalance.compareTo(amount) < 0) {
                        throw new IllegalArgumentException("Insufficient funds for withdrawal.");
                    }
                    updatedBalance = currentBalance.subtract(amount).setScale(2, RoundingMode.HALF_UP);
                } else {
                    throw new IllegalArgumentException("Unsupported transaction type: " + type);
                }

                try (PreparedStatement updPs = conn.prepareStatement(updateSql)) {
                    updPs.setBigDecimal(1, updatedBalance);
                    updPs.setInt(2, accountId);
                    updPs.executeUpdate();
                }

                transactions.insertTransaction(conn, accountId, type, amount, updatedBalance);
                conn.commit();
                return new Account(accountId, accountNumber, customerName, updatedBalance);
            } catch (Exception ex) {
                try {
                    conn.rollback();
                } catch (SQLException rbEx) {
                    ex.addSuppressed(rbEx);
                }
                if (ex instanceof SQLException sqlEx) {
                    throw sqlEx;
                }
                if (ex instanceof RuntimeException rtEx) {
                    throw rtEx;
                }
                throw new SQLException("Transaction failed: " + ex.getMessage(), ex);
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    private BigDecimal validateAndNormalize(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Amount is required.");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than 0.00.");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount cannot have more than two decimal places.");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}	