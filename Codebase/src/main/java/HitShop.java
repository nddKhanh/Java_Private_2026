import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

//Product: Đại diện cho một sản phẩm mà cửa hàng kinh doanh, chứa thông tin như tên, giá bán và số lượng tồn kho.
//Customer: Đại diện cho khách hàng mua sắm tại cửa hàng, lưu trữ thông tin để xác định người mua.
//Order: Đại diện cho một lần mua hàng, ghi nhận khách hàng nào đã mua sản phẩm gì, với số lượng bao nhiêu.

//HitShop: Đóng vai trò quản lý hoạt động của cửa hàng, cho phép thêm, xem, sửa và xóa các đơn hàng.
//Dữ liệu khách hàng, sản phẩm và đơn hàng được lưu trong MySQL (database shop_db).

public class HitShop {

    public static final Scanner sc = new Scanner(System.in);

    public static CustomerDAO customerDAO = new CustomerDAO();
    public static ProductDAO productDAO = new ProductDAO();

    public static ProductService productService = new ProductServiceImpl();
    public static OrderService orderService = new OrderServiceImpl();
    public static OrderFileStore orderFileStore = new OrderFileStore();

    public static void main(String[] args) {

        // menu cần có thêm order (mọi thứ là nhập từ bàn phím)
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

            // Lỗi khi làm việc với MySQL được chuyển về đây, báo lỗi rồi hiển thị lại menu.
            try {
                switch (choice) {
                    case 1:
                        addOrder();
                        break;
                    case 2:
                        orderService.printOrders();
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
                        saveOrders();
                        break;
                    case 8:
                        readOrders();
                        break;
                    case 0:
                        System.out.println("Tạm biệt!");
                        return;
                    default:
                        System.out.println("Lựa chọn không hợp lệ.");
                }
            } catch (SQLException e) {
                System.out.println("Lỗi cơ sở dữ liệu: " + e.getMessage());
            }
        }
    }

    private static void addOrder() throws SQLException {
        try {
            // Nhập ID của Order
            System.out.print("Nhập mã đơn hàng: ");
            String orderId = sc.nextLine();

            // Nhập thông tin Customer, nếu mã đã có thì dùng khách hàng đã lưu
            Customer customer = inputCustomer();
            Customer savedCustomer = findSavedCustomer(customer.getId());
            if (savedCustomer != null) {
                customer = savedCustomer;
            }

            // Nhập thông tin Product, nếu mã đã có thì dùng sản phẩm đã lưu
            Product product = inputProduct();
            Product savedProduct = findSavedProduct(product.getId());
            if (savedProduct != null) {
                product = savedProduct;
            }

            // Nhập số lượng mua
            System.out.print("Nhập số lượng mua: ");
            int quantity = Integer.parseInt(sc.nextLine().trim());

            Order order = new Order(orderId, customer, product, quantity);

            // Chỉ lưu khách hàng và sản phẩm mới, không lưu trùng mã
            if (savedCustomer == null) {
                customerDAO.addCustomer(customer);
            }
            if (savedProduct == null) {
                productService.addProduct(product);
            }

            orderService.addOrder(order);

            System.out.println("Thêm đơn hàng thành công!");
        } catch (NumberFormatException e) {
            System.out.println("Dữ liệu nhập phải là số.");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static Customer inputCustomer() {
        System.out.println("=== Nhập thông tin khách hàng ===");
        System.out.print("Nhập mã khách hàng: ");
        String customerId = sc.nextLine();
        System.out.print("Nhập tên khách hàng: ");
        String customerName = sc.nextLine();
        System.out.print("Nhập số điện thoại: ");
        String customerPhone = sc.nextLine();

        return new Customer(customerId, customerName, customerPhone);
    }

    // Trả về khách hàng đã lưu trong database, hoặc null nếu mã này chưa có.
    private static Customer findSavedCustomer(String customerId) throws SQLException {
        Customer savedCustomer = customerDAO.findById(customerId);

        if (savedCustomer != null) {
            System.out.println("Khách hàng " + customerId + " đã có, dùng thông tin đã lưu.");
        }

        return savedCustomer;
    }

    private static Product inputProduct() {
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

        Product product;
        switch (choice) {
            case 2:
                System.out.print("Nhập tác giả: ");
                String author = sc.nextLine();
                product = new Book(productId, productName, productPrice, productStock, author);
                break;
            case 3:
                System.out.print("Nhập thương hiệu: ");
                String brand = sc.nextLine();
                product = new Cake(productId, productName, productPrice, productStock, brand);
                break;
            default:
                product = new GeneralProduct(productId, productName, productPrice, productStock);
                break;
        }

        return product;
    }

    // Trả về sản phẩm đã lưu trong database, hoặc null nếu mã này chưa có.
    private static Product findSavedProduct(String productId) throws SQLException {
        Product savedProduct = productDAO.findById(productId);

        if (savedProduct != null) {
            System.out.println("Sản phẩm " + productId + " đã có, dùng thông tin đã lưu.");
        }

        return savedProduct;
    }

    private static void checkExpensive() throws SQLException {
        System.out.print("Nhập mã sản phẩm: ");
        String productId = sc.nextLine();

        try {
            Product product = productService.findById(productId);

            if (product.isExpensive()) {
                System.out.println("Sản phẩm đắt");
            } else {
                System.out.println("Sản phẩm không đắt");
            }
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static void deleteOrder() throws SQLException {
        System.out.print("Nhập mã đơn hàng cần xóa: ");
        String orderId = sc.nextLine();

        try {
            orderService.deleteOrder(orderId);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    private static void updateOrder() throws SQLException {
        System.out.print("Nhập mã đơn hàng cần sửa: ");
        String orderId = sc.nextLine();

        try {
            orderService.updateOrder(orderId);
        } catch (NumberFormatException e) {
            System.out.println("Dữ liệu nhập phải là số.");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        }
    }

    public static void updateOrderDetails(Order orderUpdate) throws SQLException {
        System.out.println("=== Chọn thông tin cần sửa ===");
        System.out.println("1. Sửa ID đơn hàng");
        System.out.println("2. Sửa Customer");
        System.out.println("3. Sửa Product");
        System.out.println("4. Sửa số lượng mua");
        System.out.print("Nhập lựa chọn: ");

        int choice = Integer.parseInt(sc.nextLine().trim());

        switch (choice) {
            case 1:
                System.out.print("Nhập ID mới: ");
                String newId = sc.nextLine();
                orderUpdate.setId(newId);
                break;

            case 2:
                Customer customer = inputCustomer();
                Customer savedCustomer = findSavedCustomer(customer.getId());

                if (savedCustomer != null) {
                    orderUpdate.setCustomer(savedCustomer);
                } else {
                    orderUpdate.setCustomer(customer);
                    customerDAO.addCustomer(customer);
                }
                break;

            case 3:
                Product product = inputProduct();
                Product savedProduct = findSavedProduct(product.getId());

                if (savedProduct != null) {
                    orderUpdate.setProduct(savedProduct);
                } else {
                    orderUpdate.setProduct(product);
                    productService.addProduct(product);
                }
                break;

            case 4:
                System.out.print("Nhập số lượng mua mới: ");
                int quantity = Integer.parseInt(sc.nextLine().trim());
                orderUpdate.setQuantity(quantity);
                break;

            default:
                throw new IllegalArgumentException("Lựa chọn không hợp lệ!");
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

        PaymentService paymentService;
        switch (choice) {
            case 1:
                paymentService = new MoMoPaymentService();
                break;
            case 2:
                paymentService = new BankPaymentService();
                break;
            default:
                System.out.println("Lựa chọn không hợp lệ!");
                return;
        }

        paymentService.pay(orderId);
    }

    private static void saveOrders() throws SQLException {
        // Lấy danh sách từ database trước khi mở file, để lỗi SQL không xóa nội dung file cũ
        List<Order> orders = orderService.getOrders();

        try {
            orderFileStore.writeOrders(orders);
            System.out.println("Lưu danh sách đơn hàng thành công.");
        } catch (IOException e) {
            System.out.println("Không thể ghi file.");
        }
    }

    private static void readOrders() {
        try {
            List<String> lines = orderFileStore.readLines();

            if (lines.isEmpty()) {
                System.out.println("File không có đơn hàng nào.");
                return;
            }

            for (String line : lines) {
                System.out.println(line);
            }
        } catch (NoSuchFileException e) {
            System.out.println("Không tìm thấy file orders.txt.");
        } catch (IOException e) {
            System.out.println("Không thể đọc file.");
        }
    }
}
