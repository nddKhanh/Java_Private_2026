package service.impl;

import service.PaymentService;

public class BankPaymentService implements PaymentService {

    @Override
    public String pay(String orderId) {
        return "Đơn hàng " + orderId + " của bạn đã được thanh toán thành công qua HITBank";
    }
}
