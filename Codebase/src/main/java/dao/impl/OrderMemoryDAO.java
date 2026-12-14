package dao.impl;

import dao.OrderDAO;
import model.Order;

import java.util.ArrayList;
import java.util.List;

// Lưu đơn hàng trong bộ nhớ, dùng để chạy thử HitShop không cần MySQL.
public class OrderMemoryDAO implements OrderDAO {
    private final List<Order> orders = new ArrayList<>();

    @Override
    public void addOrder(Order order) {
        orders.add(order);
    }

    @Override
    public Order findById(String id) {
        for (Order order : orders) {
            if (order.getId().equals(id)) {
                return order;
            }
        }
        return null;
    }

    @Override
    public List<Order> findAll() {
        return new ArrayList<>(orders);
    }

    @Override
    public boolean updateOrder(String oldId, Order order) {
        for (int i = 0; i < orders.size(); i++) {
            Order savedOrder = orders.get(i);
            // Service có thể sửa trực tiếp object đang nằm trong danh sách (kể cả đổi mã),
            // nên đơn cần cập nhật là đơn có mã cũ hoặc chính object đó.
            if (savedOrder == order || savedOrder.getId().equals(oldId)) {
                orders.set(i, order);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean deleteOrder(String id) {
        Order order = findById(id);
        if (order == null) {
            return false;
        }
        orders.remove(order);
        return true;
    }
}
