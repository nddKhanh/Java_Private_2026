import java.sql.SQLException;
import java.util.List;

public interface OrderService {
    void addOrder(Order order) throws SQLException;
    void printOrders() throws SQLException;
    void updateOrder(String id) throws SQLException;
    void deleteOrder(String id) throws SQLException;
    List<Order> getOrders() throws SQLException;
}
