package dao.impl;

import dao.CustomerDAO;
import model.Customer;

import java.util.ArrayList;
import java.util.List;

// Lưu khách hàng trong bộ nhớ, dùng để chạy thử HitShop không cần MySQL.
public class CustomerMemoryDAO implements CustomerDAO {
    private final List<Customer> customers = new ArrayList<>();

    public CustomerMemoryDAO() {
        customers.add(new Customer("C01", "Linh Nguyễn", "0900000001"));
        customers.add(new Customer("C02", "An", "0900000002"));
    }

    @Override
    public void addCustomer(Customer customer) {
        customers.add(customer);
    }

    @Override
    public Customer findById(String id) {
        for (Customer customer : customers) {
            if (customer.getId().equals(id)) {
                return customer;
            }
        }
        return null;
    }
}
