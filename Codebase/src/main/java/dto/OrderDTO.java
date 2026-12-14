package dto;

// Dữ liệu người dùng nhập khi thêm đơn hàng.
public class OrderDTO {
    private String id;
    private CustomerDTO customer;
    private ProductDTO product;
    private int quantity;

    public OrderDTO(String id, CustomerDTO customer, ProductDTO product, int quantity) {
        this.id = id;
        this.customer = customer;
        this.product = product;
        this.quantity = quantity;
    }

    public String getId() {
        return id;
    }

    public CustomerDTO getCustomer() {
        return customer;
    }

    public ProductDTO getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }
}
