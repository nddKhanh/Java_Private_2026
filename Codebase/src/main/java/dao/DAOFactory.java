package dao;

import config.AppConfig;
import dao.impl.CustomerDAOImpl;
import dao.impl.CustomerMemoryDAO;
import dao.impl.OrderDAOImpl;
import dao.impl.OrderMemoryDAO;
import dao.impl.ProductDAOImpl;
import dao.impl.ProductMemoryDAO;

// Factory: chọn implementation DAO theo dao.type trong application.properties.
public class DAOFactory {

    private static boolean isMemory() {
        return AppConfig.getInstance().getDaoType().equals("memory");
    }

    public static CustomerDAO createCustomerDAO() {
        if (isMemory()) {
            return new CustomerMemoryDAO();
        }
        return new CustomerDAOImpl();
    }

    public static ProductDAO createProductDAO() {
        if (isMemory()) {
            return new ProductMemoryDAO();
        }
        return new ProductDAOImpl();
    }

    public static OrderDAO createOrderDAO(CustomerDAO customerDAO, ProductDAO productDAO) {
        if (isMemory()) {
            return new OrderMemoryDAO();
        }
        return new OrderDAOImpl(customerDAO, productDAO);
    }
}
