package service.impl;

import dao.CustomerDAO;
import dao.OrderDAO;
import dao.OrderFileStore;
import dao.ProductDAO;
import dto.CustomerDTO;
import dto.OrderDTO;
import dto.ProductDTO;
import model.Book;
import model.Cake;
import model.Customer;
import model.GeneralProduct;
import model.Order;
import model.Product;
import service.OrderService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class OrderServiceImpl implements OrderService {
    private final OrderDAO orderDAO;
    private final CustomerDAO customerDAO;
    private final ProductDAO productDAO;
    private final OrderFileStore orderFileStore;

    public OrderServiceImpl(OrderDAO orderDAO, CustomerDAO customerDAO, ProductDAO productDAO,
                            OrderFileStore orderFileStore) {
        this.orderDAO = orderDAO;
        this.customerDAO = customerDAO;
        this.productDAO = productDAO;
        this.orderFileStore = orderFileStore;
    }

    @Override
    public void addOrder(OrderDTO orderDTO) throws SQLException {
        if (orderDTO == null) {
            throw new IllegalArgumentException("Đơn hàng không hợp lệ!");
        }

        if (orderDAO.findById(orderDTO.getId()) != null) {
            throw new IllegalArgumentException("Mã đơn hàng đã tồn tại!");
        }

        // Mã khách hàng đã có thì dùng khách hàng đã lưu, chưa có thì tạo mới từ DTO
        Customer savedCustomer = customerDAO.findById(orderDTO.getCustomer().getId());
        Customer customer = savedCustomer;
        if (customer == null) {
            customer = toCustomer(orderDTO.getCustomer());
        }

        // Mã sản phẩm đã có thì dùng sản phẩm đã lưu, chưa có thì tạo mới từ DTO
        Product savedProduct = productDAO.findById(orderDTO.getProduct().getId());
        Product product = savedProduct;
        if (product == null) {
            product = toProduct(orderDTO.getProduct());
        }

        // Constructor của Order kiểm tra số lượng và tồn kho
        Order order = new Order(orderDTO.getId(), customer, product, orderDTO.getQuantity());

        // Chỉ lưu khách hàng và sản phẩm mới, không lưu trùng mã
        if (savedCustomer == null) {
            customerDAO.addCustomer(customer);
        }
        if (savedProduct == null) {
            productDAO.addProduct(product);
        }

        orderDAO.addOrder(order);
    }

    @Override
    public List<Order> getOrders() throws SQLException {
        return orderDAO.findAll();
    }

    @Override
    public void updateOrderId(String id, String newId) throws SQLException {
        Order order = findOrder(id);
        order.setId(newId);

        // Cập nhật theo mã cũ vì người dùng vừa sửa mã đơn hàng.
        saveUpdatedOrder(id, order);
    }

    @Override
    public void updateOrderCustomer(String id, CustomerDTO customerDTO) throws SQLException {
        Order order = findOrder(id);

        Customer savedCustomer = customerDAO.findById(customerDTO.getId());
        if (savedCustomer != null) {
            order.setCustomer(savedCustomer);
        } else {
            Customer customer = toCustomer(customerDTO);
            order.setCustomer(customer);
            customerDAO.addCustomer(customer);
        }

        saveUpdatedOrder(id, order);
    }

    @Override
    public void updateOrderProduct(String id, ProductDTO productDTO) throws SQLException {
        Order order = findOrder(id);

        Product savedProduct = productDAO.findById(productDTO.getId());
        if (savedProduct != null) {
            order.setProduct(savedProduct);
        } else {
            Product product = toProduct(productDTO);
            // setProduct kiểm tra tồn kho trước khi lưu sản phẩm mới
            order.setProduct(product);
            productDAO.addProduct(product);
        }

        saveUpdatedOrder(id, order);
    }

    @Override
    public void updateOrderQuantity(String id, int quantity) throws SQLException {
        Order order = findOrder(id);
        order.setQuantity(quantity);

        saveUpdatedOrder(id, order);
    }

    @Override
    public void deleteOrder(String id) throws SQLException {
        boolean deleted = orderDAO.deleteOrder(id);
        if (!deleted) {
            throw new IllegalArgumentException("Không tìm thấy đơn hàng!");
        }
    }

    @Override
    public void saveOrdersToFile() throws SQLException, IOException {
        // Lấy danh sách từ database trước khi mở file, để lỗi SQL không xóa nội dung file cũ
        List<Order> orders = orderDAO.findAll();
        orderFileStore.writeOrders(orders);
    }

    @Override
    public List<String> readOrdersFromFile() throws IOException {
        return orderFileStore.readLines();
    }

    // Tìm đơn hàng theo mã, không có thì báo lỗi.
    private Order findOrder(String id) throws SQLException {
        Order order = orderDAO.findById(id);
        if (order == null) {
            throw new IllegalArgumentException("Không tìm thấy đơn hàng!");
        }
        return order;
    }

    private void saveUpdatedOrder(String oldId, Order order) throws SQLException {
        boolean updated = orderDAO.updateOrder(oldId, order);
        if (!updated) {
            throw new IllegalArgumentException("Không tìm thấy đơn hàng!");
        }
    }

    // Chuyển DTO thành model; constructor của model kiểm tra dữ liệu.
    private Customer toCustomer(CustomerDTO customerDTO) {
        return new Customer(customerDTO.getId(), customerDTO.getName(), customerDTO.getPhone());
    }

    private Product toProduct(ProductDTO productDTO) {
        String id = productDTO.getId();
        String name = productDTO.getName();
        double price = productDTO.getPrice();
        int stock = productDTO.getStock();

        switch (productDTO.getType()) {
            case "BOOK":
                return new Book(id, name, price, stock, productDTO.getAuthor());
            case "CAKE":
                return new Cake(id, name, price, stock, productDTO.getBrand());
            default:
                return new GeneralProduct(id, name, price, stock);
        }
    }
}
