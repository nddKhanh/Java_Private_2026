import controller.OrderController;
import controller.PaymentController;
import controller.ProductController;
import dao.CustomerDAO;
import dao.DAOFactory;
import dao.OrderDAO;
import dao.OrderFileStore;
import dao.ProductDAO;
import dto.CustomerDTO;
import dto.OrderDTO;
import dto.ProductDTO;
import service.OrderService;
import service.ProductService;
import service.impl.OrderServiceImpl;
import service.impl.ProductServiceImpl;

import java.util.Scanner;

//Product: Đại diện cho một sản phẩm mà cửa hàng kinh doanh, chứa thông tin như tên, giá bán và số lượng tồn kho.
//Customer: Đại diện cho khách hàng mua sắm tại cửa hàng, lưu trữ thông tin để xác định người mua.
//Order: Đại diện cho một lần mua hàng, ghi nhận khách hàng nào đã mua sản phẩm gì, với số lượng bao nhiêu.

//HitShop: Giao diện console của cửa hàng. Hiển thị menu, đọc dữ liệu nhập
//và in kết quả do Controller trả về. Method main là composition root: nơi duy nhất
//tạo các DAO, Service, Controller và nối chúng với nhau.

public class HitShop {

    public static final Scanner sc = new Scanner(System.in);

    public static OrderController orderController;
    public static ProductController productController;
    public static PaymentController paymentController;

    public static void main(String[] args) {
        // Composition root: tạo và lắp các object từ tầng dưới lên.
        CustomerDAO customerDAO = DAOFactory.createCustomerDAO();
        ProductDAO productDAO = DAOFactory.createProductDAO();
        OrderDAO orderDAO = DAOFactory.createOrderDAO(customerDAO, productDAO);
        OrderFileStore orderFileStore = new OrderFileStore();

        ProductService productService = new ProductServiceImpl(productDAO);
        OrderService orderService = new OrderServiceImpl(orderDAO, customerDAO, productDAO, orderFileStore);

        orderController = new OrderController(orderService);
        productController = new ProductController(productService);
        paymentController = new PaymentController();

        while (true) {
            System.out.println();
            System.out.println("===== HITSHOP - QUẢN LÝ ĐƠN HÀNG =====");
            System.out.println("1. Thêm đơn hàng");
            System.out.println("2. Xem danh sách đơn hàng");
            System.out.println("3. Sửa đơn hàng theo ID");
            System.out.println("4. Xóa đơn hàng theo ID");
            System.out.println("5. Kiểm tra sản phẩm có đắt không");
            System.out.println("6. Thanh toán đơn hàng");
            System.out.println("7. Lưu danh sách đơn hàng ra file");
            System.out.println("8. Đọc danh sách đơn hàng từ file");
            System.out.println("0. Thoát");

            System.out.print("Chọn chức năng: ");

            int choice;
            try {
                choice = Integer.parseInt(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Lựa chọn phải là số nguyên.");
                continue;
            }

            switch (choice) {
                case 1:
                    addOrder();
                    break;
                case 2:
                    System.out.println(orderController.getOrderList());
                    break;
                case 3:
                    updateOrder();
                    break;
                case 4:
                    deleteOrder();
                    break;
                case 5:
                    checkExpensive();
                    break;
                case 6:
                    payOrder();
                    break;
                case 7:
                    System.out.println(orderController.saveOrders());
                    break;
                case 8:
                    System.out.println(orderController.readOrders());
                    break;
                case 0:
                    System.out.println("Tạm biệt!");
                    return;
                default:
                    System.out.println("Lựa chọn không hợp lệ.");
            }
        }
    }

    private static void addOrder() {
        try {
            System.out.print("Nhập mã đơn hàng: ");
            String orderId = sc.nextLine();

            CustomerDTO customer = inputCustomer();
            ProductDTO product = inputProduct();

            System.out.print("Nhập số lượng mua: ");
            int quantity = Integer.parseInt(sc.nextLine().trim());

            OrderDTO orderDTO = new OrderDTO(orderId, customer, product, quantity);
            System.out.println(orderController.addOrder(orderDTO));
        } catch (NumberFormatException e) {
            System.out.println("Dữ liệu nhập phải là số.");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static CustomerDTO inputCustomer() {
        System.out.println("=== Nhập thông tin khách hàng ===");
        System.out.print("Nhập mã khách hàng: ");
        String customerId = sc.nextLine();
        System.out.print("Nhập tên khách hàng: ");
        String customerName = sc.nextLine();
        System.out.print("Nhập số điện thoại: ");
        String customerPhone = sc.nextLine();

        return new CustomerDTO(customerId, customerName, customerPhone);
    }

    private static ProductDTO inputProduct() {
        System.out.println("=== Chọn loại sản phẩm ===");
        System.out.println("1. Product - Sản phẩm thông thường");
        System.out.println("2. Book - Sách");
        System.out.println("3. Cake - Bánh");
        System.out.print("Nhập lựa chọn: ");
        int choice = Integer.parseInt(sc.nextLine().trim());

        if (choice < 1 || choice > 3) {
            throw new IllegalArgumentException("Lựa chọn không hợp lệ!");
        }

        System.out.println("=== Nhập thông tin sản phẩm ===");
        System.out.print("Nhập mã sản phẩm: ");
        String productId = sc.nextLine();
        System.out.print("Nhập tên sản phẩm: ");
        String productName = sc.nextLine();
        System.out.print("Nhập giá sản phẩm: ");
        double productPrice = Double.parseDouble(sc.nextLine().trim());
        System.out.print("Nhập tồn kho: ");
        int productStock = Integer.parseInt(sc.nextLine().trim());

        switch (choice) {
            case 2:
                System.out.print("Nhập tác giả: ");
                String author = sc.nextLine();
                return new ProductDTO("BOOK", productId, productName, productPrice, productStock, author, null);
            case 3:
                System.out.print("Nhập thương hiệu: ");
                String brand = sc.nextLine();
                return new ProductDTO("CAKE", productId, productName, productPrice, productStock, null, brand);
            default:
                return new ProductDTO("GENERAL", productId, productName, productPrice, productStock, null, null);
        }
    }

    private static void checkExpensive() {
        System.out.print("Nhập mã sản phẩm: ");
        String productId = sc.nextLine();

        System.out.println(productController.checkExpensive(productId));
    }

    private static void deleteOrder() {
        System.out.print("Nhập mã đơn hàng cần xóa: ");
        String orderId = sc.nextLine();

        System.out.println(orderController.deleteOrder(orderId));
    }

    private static void updateOrder() {
        try {
            System.out.print("Nhập mã đơn hàng cần sửa: ");
            String orderId = sc.nextLine();

            System.out.println("=== Chọn thông tin cần sửa ===");
            System.out.println("1. Sửa ID đơn hàng");
            System.out.println("2. Sửa Customer");
            System.out.println("3. Sửa Product");
            System.out.println("4. Sửa số lượng mua");
            System.out.print("Nhập lựa chọn: ");
            int choice = Integer.parseInt(sc.nextLine().trim());

            String result;
            switch (choice) {
                case 1:
                    System.out.print("Nhập ID mới: ");
                    String newId = sc.nextLine();
                    result = orderController.updateOrderId(orderId, newId);
                    break;
                case 2:
                    CustomerDTO customer = inputCustomer();
                    result = orderController.updateOrderCustomer(orderId, customer);
                    break;
                case 3:
                    ProductDTO product = inputProduct();
                    result = orderController.updateOrderProduct(orderId, product);
                    break;
                case 4:
                    System.out.print("Nhập số lượng mua mới: ");
                    int quantity = Integer.parseInt(sc.nextLine().trim());
                    result = orderController.updateOrderQuantity(orderId, quantity);
                    break;
                default:
                    result = "Lựa chọn không hợp lệ!";
            }

            System.out.println(result);
        } catch (NumberFormatException e) {
            System.out.println("Dữ liệu nhập phải là số.");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static void payOrder() {
        System.out.print("Nhập mã đơn hàng cần thanh toán: ");
        String orderId = sc.nextLine();

        System.out.println("=== Chọn hình thức thanh toán ===");
        System.out.println("1. MoMo");
        System.out.println("2. HITBank");
        System.out.print("Nhập lựa chọn: ");

        int choice;
        try {
            choice = Integer.parseInt(sc.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("Lựa chọn phải là số nguyên.");
            return;
        }

        System.out.println(paymentController.pay(orderId, choice));
    }
}
