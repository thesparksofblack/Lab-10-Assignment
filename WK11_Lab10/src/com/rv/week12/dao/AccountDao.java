package com.rv.week12.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.rv.week12.model.Account;

public class AccountDao {

    public Account findByCredentials(String number, String pin) throws SQLException {
        String sql = "SELECT account_id, account_number, customer_name, balance "
                + "FROM accounts WHERE account_number=? AND pin_hash=?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, number);
            p.setString(2, pin);
            try (ResultSet r = p.executeQuery()) {
                if (r.next()) {
                    return new Account(
                            r.getInt("account_id"),
                            r.getString("account_number"),
                            r.getString("customer_name"),
                            r.getBigDecimal("balance"));
                }
            }
        }
        return null;
    }

    public Account findById(int id) throws SQLException {
        String sql = "SELECT account_id, account_number, customer_name, balance "
                + "FROM accounts WHERE account_id=?";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, id);
            try (ResultSet r = p.executeQuery()) {
                if (r.next()) {
                    return new Account(
                            r.getInt("account_id"),
                            r.getString("account_number"),
                            r.getString("customer_name"),
                            r.getBigDecimal("balance"));
                }
            }
        }
        return null;
    }
}