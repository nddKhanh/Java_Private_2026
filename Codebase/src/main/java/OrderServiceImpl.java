import java.sql.SQLException;
import java.util.List;

public class OrderServiceImpl implements OrderService {
    private OrderDAO orderDAO = new OrderDAO();

    @Override
    public void addOrder(Order order) throws SQLException {
        if (order == null) {
            throw new IllegalArgumentException("Đơn hàng không hợp lệ!");
        }

        Order savedOrder = orderDAO.findById(order.getId());
        if (savedOrder != null) {
            throw new IllegalArgumentException("Mã đơn hàng đã tồn tại!");
        }

        orderDAO.addOrder(order);
    }

    @Override
    public void printOrders() throws SQLException {
        List<Order> orders = orderDAO.findAll();

        if (orders.isEmpty()) {
            System.out.println("Danh sách đơn hàng trống!");
            return;
        }

        for (Order order : orders) {
            System.out.println(order.toString());
        }
    }

    @Override
    public void updateOrder(String id) throws SQLException {
        Order order = orderDAO.findById(id);
        if (order == null) {
            throw new IllegalArgumentException("Không tìm thấy đơn hàng!");
        }

        HitShop.updateOrderDetails(order);

        // Cập nhật theo mã cũ vì người dùng có thể vừa sửa mã đơn hàng.
        orderDAO.updateOrder(id, order);
        System.out.println("Sửa đơn hàng thành công!");
    }

    @Override
    public void deleteOrder(String id) throws SQLException {
        orderDAO.deleteOrder(id);
        System.out.println("Xóa đơn hàng thành công!");
    }

    @Override
    public List<Order> getOrders() throws SQLException {
        return orderDAO.findAll();
    }
}
