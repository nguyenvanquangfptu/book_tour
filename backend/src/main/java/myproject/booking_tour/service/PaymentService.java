package myproject.booking_tour.service;

import myproject.booking_tour.dto.request.PaymentRequest;
import myproject.booking_tour.dto.response.PaymentResponse;

import java.util.List;

public interface PaymentService {
    PaymentResponse createPayment(PaymentRequest request);
    PaymentResponse getPaymentById(Long id, Long userId, boolean isAdmin);
    PaymentResponse updatePaymentStatus(Long id, String status);
    List<PaymentResponse> getAllPayments(Long userId, boolean isAdmin);
    /**
     * @param userId  nguoi dang dang nhap - phai la chu cua booking
     * @param isAdmin admin duoc tao link ho khach
     */
    String createPaymentUrl(Long bookingId, Long userId, boolean isAdmin);

    /**
     * Hoi PayOS trang thai that cua mot don hang roi ghi nhan.
     *
     * @return trang thai PayOS (PAID, PENDING, CANCELLED...)
     */
    String syncPayOSPayment(String orderCode);
    void processPayOSWebhook(vn.payos.model.webhooks.Webhook webhookBody);
    Long getPaymentOwnerUserIdByOrderCode(String orderCode);
}
