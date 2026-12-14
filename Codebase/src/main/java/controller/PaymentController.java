package controller;

import service.PaymentService;
import service.PaymentServiceFactory;

// Nhận yêu cầu thanh toán, lấy hình thức thanh toán từ Factory và trả kết quả cần hiển thị.
public class PaymentController {

    public String pay(String orderId, int method) {
        try {
            PaymentService paymentService = PaymentServiceFactory.create(method);
            return paymentService.pay(orderId);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }
}
