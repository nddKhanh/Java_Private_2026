package model;

public class Order {
    private String id;
    private Customer customer;
    private Product product;
    private int quantity;

    public Order(String id, Customer customer, Product product, int quantity) {
        setId(id);
        setCustomer(customer);
        setProduct(product);
        setQuantity(quantity);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Mã đơn hàng không được rỗng");
        }
        this.id = id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        if (customer == null) {
            throw new IllegalArgumentException("Khách hàng không hợp lệ");
        }
        this.customer = customer;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Sản phẩm không hợp lệ");
        }

        if (quantity > product.getStock()) {
            throw new IllegalArgumentException("Số lượng hiện tại vượt tồn kho sản phẩm mới");
        }

        this.product = product;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Số lượng phải lớn hơn 0");
        }

        if (quantity > product.getStock()) {
            throw new IllegalArgumentException("Số lượng vượt tồn kho");
        }

        this.quantity = quantity;
    }

    public double getTotal() {
        return product.getPrice() * quantity;
    }

    @Override
    public String toString() {
        return id
                + " | Khách: " + customer.getName()
                + " | Sản phẩm: " + product.getName()
                + " | SL: " + quantity
                + " | Tổng: " + getTotal();
    }
}
