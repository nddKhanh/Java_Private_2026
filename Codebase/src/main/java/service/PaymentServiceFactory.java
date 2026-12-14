package service;

import service.impl.BankPaymentService;
import service.impl.MoMoPaymentService;

// Factory: nơi duy nhất quyết định tạo hình thức thanh toán nào.
public class PaymentServiceFactory {

    public static PaymentService create(int method) {
        switch (method) {
            case 1:
                return new MoMoPaymentService();
            case 2:
                return new BankPaymentService();
            default:
                throw new IllegalArgumentException("Lựa chọn không hợp lệ!");
        }
    }
}
