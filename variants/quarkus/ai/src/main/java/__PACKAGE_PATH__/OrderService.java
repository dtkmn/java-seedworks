package __PACKAGE_NAME__;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ServiceUnavailableException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;
import javax.sql.DataSource;

@ApplicationScoped
public class OrderService {
    private final DataSource database;

    public OrderService(DataSource database) {
        this.database = database;
    }

    public Optional<OrderFacts> findOrder(String owner, long orderId) {
        return lookup(owner, orderId, """
            select id, status from purchase_order where id = ? and owner_id = ?
            """, row -> new OrderFacts(row.getLong("id"), row.getString("status")));
    }

    public Optional<ShipmentFacts> findShipment(String owner, long orderId) {
        return lookup(owner, orderId, """
            select s.order_id, s.status, s.delay_reason, s.estimated_delivery
            from shipment s join purchase_order o on o.id = s.order_id
            where o.id = ? and o.owner_id = ?
            """, row -> new ShipmentFacts(row.getLong("order_id"), row.getString("status"),
                row.getString("delay_reason"), row.getObject("estimated_delivery", LocalDate.class)));
    }

    private <T> Optional<T> lookup(String owner, long orderId, String sql, RowMapper<T> mapper) {
        if (owner == null || owner.isBlank() || orderId <= 0) {
            throw new IllegalArgumentException("Invalid order lookup");
        }
        try (var connection = database.getConnection();
             var query = connection.prepareStatement(sql)) {
            query.setQueryTimeout(5);
            query.setLong(1, orderId);
            query.setString(2, owner);
            try (var row = query.executeQuery()) {
                return row.next() ? Optional.of(mapper.read(row)) : Optional.empty();
            }
        } catch (SQLException unavailable) {
            throw new ServiceUnavailableException();
        }
    }

    private interface RowMapper<T> {
        T read(ResultSet row) throws SQLException;
    }

    public record OrderFacts(long id, String status) {}
    public record ShipmentFacts(long orderId, String status, String delayReason, LocalDate estimatedDelivery) {}
}
