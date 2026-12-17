package org.camping.repository;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import org.camping.model.*;
import org.camping.exception.*;

public class SubscriptionRepository {
    public static final String FILE_URL = "jdbc:h2:./data/camping";
    private final String url;
    public SubscriptionRepository(String url) { this.url = url; }
    private Connection open() throws SQLException { return DriverManager.getConnection(url, "sa", ""); }

    public void initDatabase() {
        try (InputStream input = getClass().getResourceAsStream("/schema.sql"); Connection c = open()) {
            if (input == null) throw new IOException("Отсутствует schema.sql");
            for (String ddl : new String(input.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
                if (!ddl.isBlank()) try (PreparedStatement p = c.prepareStatement(ddl)) { p.execute(); }
            }
        } catch (IOException | SQLException e) { throw new DataAccessException(e); }
    }

    public void save(String email, String phone, Tent order) throws DuplicateSubscriptionException {
        String insert = """
                INSERT INTO subscriptions(email,phone,owner_name,sub_type,plan_name,base_price,balance,
                    licenses_count,promo_code,promo_discount,promo_until) VALUES(?,?,?,?,?,?,?,?,?,?,?)
                """;
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try (PreparedStatement p = c.prepareStatement(insert);
                 PreparedStatement bag = c.prepareStatement("""
                    INSERT INTO subscription_options(subscription_email,option_name,option_price,warm) VALUES(?,?,?,?)
                    """)) {
                PromoCode promo = order instanceof UserTent u ? u.getPromo() : null;
                p.setString(1,email); p.setString(2,phone); p.setString(3,order.getOwner());
                p.setString(4,order instanceof CorporateTent ? "CORPORATE" : "USER");
                p.setString(5,order.getTariff().name()); p.setBigDecimal(6,order.getBasePrice());
                p.setBigDecimal(7,order.getBalance());
                p.setInt(8,order instanceof CorporateTent club ? club.getKits() : 1);
                p.setString(9,promo == null ? null : promo.code());
                p.setObject(10,promo == null ? null : promo.percent());
                p.setObject(11,promo == null ? null : promo.expirationDate());
                p.executeUpdate();
                for (SleepingBag b : order.getBags()) {
                    bag.setString(1,email); bag.setString(2,b.name()); bag.setBigDecimal(3,b.price());
                    bag.setBoolean(4,b.warm()); bag.addBatch();
                }
                bag.executeBatch();
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                if (e instanceof SQLException sql && "23505".equals(sql.getSQLState()))
                    throw new DuplicateSubscriptionException("Email уже зарегистрирован: " + email);
                throw e;
            }
        } catch (SQLException e) { throw new DataAccessException(e); }
    }

    private Client read(Connection c, ResultSet rs) throws SQLException {
        String email = rs.getString("email"), owner = rs.getString("owner_name");
        Tariff tariff = Tariff.valueOf(rs.getString("plan_name"));
        BigDecimal price = rs.getBigDecimal("base_price"), balance = rs.getBigDecimal("balance");
        Tent order;
        if ("CORPORATE".equals(rs.getString("sub_type"))) {
            order = new CorporateTent(owner,price,tariff,balance,rs.getInt("licenses_count"));
        } else {
            String code = rs.getString("promo_code");
            PromoCode promo = code == null ? null : new PromoCode(code,rs.getInt("promo_discount"),
                    rs.getObject("promo_until",LocalDate.class));
            order = UserTent.restore(owner,price,tariff,balance,promo);
        }
        try (PreparedStatement p = c.prepareStatement("SELECT * FROM subscription_options WHERE subscription_email=? ORDER BY id")) {
            p.setString(1,email);
            try (ResultSet options = p.executeQuery()) {
                while (options.next()) order.addBag(new SleepingBag(options.getString("option_name"),
                        options.getBigDecimal("option_price"),options.getBoolean("warm")));
            }
        }
        return new Client(email,rs.getString("phone"),order);
    }

    private Optional<Client> lookup(Connection c, String email, boolean lock) throws SQLException {
        String sql = lock ? "SELECT * FROM subscriptions WHERE email=? FOR UPDATE" : "SELECT * FROM subscriptions WHERE email=?";
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1,email);
            try (ResultSet rs = p.executeQuery()) { return rs.next() ? Optional.of(read(c,rs)) : Optional.empty(); }
        }
    }

    public Optional<Client> findByEmail(String email) {
        try (Connection c = open()) { return lookup(c,email,false); }
        catch (SQLException e) { throw new DataAccessException(e); }
    }

    public List<Client> findAll() {
        List<Client> clients = new ArrayList<>();
        try (Connection c = open(); PreparedStatement p = c.prepareStatement("SELECT * FROM subscriptions ORDER BY email");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) clients.add(read(c,rs));
            return clients;
        } catch (SQLException e) { throw new DataAccessException(e); }
    }

    public record Payment(String email, String phone, BigDecimal amount) {}
    public Payment debit(String email) throws SubscriptionNotFoundException, InsufficientFundsException, PromoCodeExpiredException {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try (PreparedStatement p = c.prepareStatement("UPDATE subscriptions SET balance=? WHERE email=?")) {
                Client client = lookup(c,email,true).orElseThrow(() -> new SubscriptionNotFoundException("Клиент не найден: " + email));
                BigDecimal amount = client.order().pay();
                p.setBigDecimal(1,client.order().getBalance()); p.setString(2,email); p.executeUpdate();
                c.commit();
                return new Payment(email,client.phone(),amount);
            } catch (SQLException | RuntimeException | SubscriptionNotFoundException | InsufficientFundsException | PromoCodeExpiredException e) {
                c.rollback(); throw e;
            }
        } catch (SQLException e) { throw new DataAccessException(e); }
    }
}
