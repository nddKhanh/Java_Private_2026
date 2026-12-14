package controller;

import dto.CustomerDTO;
import dto.OrderDTO;
import dto.ProductDTO;
import model.Order;
import service.OrderService;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.sql.SQLException;
import java.util.List;

// Nhận yêu cầu liên quan đến đơn hàng, gọi Service và trả nội dung cần hiển thị.
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    public String addOrder(OrderDTO orderDTO) {
        try {
            orderService.addOrder(orderDTO);
            return "Thêm đơn hàng thành công!";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }

    public String getOrderList() {
        try {
            List<Order> orders = orderService.getOrders();

            if (orders.isEmpty()) {
                return "Danh sách đơn hàng trống!";
            }

            String result = "";
            for (Order order : orders) {
                result += order.toString() + "\n";
            }
            return result.trim();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }

    public String updateOrderId(String id, String newId) {
        try {
            orderService.updateOrderId(id, newId);
            return "Sửa đơn hàng thành công!";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }

    public String updateOrderCustomer(String id, CustomerDTO customerDTO) {
        try {
            orderService.updateOrderCustomer(id, customerDTO);
            return "Sửa đơn hàng thành công!";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }

    public String updateOrderProduct(String id, ProductDTO productDTO) {
        try {
            orderService.updateOrderProduct(id, productDTO);
            return "Sửa đơn hàng thành công!";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }

    public String updateOrderQuantity(String id, int quantity) {
        try {
            orderService.updateOrderQuantity(id, quantity);
            return "Sửa đơn hàng thành công!";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }

    public String deleteOrder(String id) {
        try {
            orderService.deleteOrder(id);
            return "Xóa đơn hàng thành công!";
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        }
    }

    public String saveOrders() {
        try {
            orderService.saveOrdersToFile();
            return "Lưu danh sách đơn hàng thành công.";
        } catch (SQLException e) {
            return "Lỗi cơ sở dữ liệu: " + e.getMessage();
        } catch (IOException e) {
            return "Không thể ghi file.";
        }
    }

    public String readOrders() {
        try {
            List<String> lines = orderService.readOrdersFromFile();

            if (lines.isEmpty()) {
                return "File không có đơn hàng nào.";
            }

            String result = "";
            for (String line : lines) {
                result += line + "\n";
            }
            return result.trim();
        } catch (NoSuchFileException e) {
            return "Không tìm thấy file orders.txt.";
        } catch (IOException e) {
            return "Không thể đọc file.";
        }
    }
}
