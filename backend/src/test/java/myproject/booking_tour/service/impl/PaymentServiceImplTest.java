package myproject.booking_tour.service.impl;

import myproject.booking_tour.dto.request.PaymentRequest;
import myproject.booking_tour.dto.response.PaymentResponse;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Payment;
import myproject.booking_tour.mapper.PaymentMapper;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.PaymentRepository;
import myproject.booking_tour.service.PayOSReconciliationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.payos.PayOS;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private PaymentMapper paymentMapper;
    @Mock
    private PayOSReconciliationService reconciliationService;
    @Mock
    private myproject.booking_tour.service.PayOSStatusReader payOSStatusReader;
    @Mock
    private myproject.booking_tour.repository.EntityLocker entityLocker;
    @org.mockito.Spy
    private org.springframework.transaction.support.TransactionTemplate transactionTemplate =
            new org.springframework.transaction.support.TransactionTemplate(
                    mock(org.springframework.transaction.PlatformTransactionManager.class));
    @Mock(answer = org.mockito.Answers.RETURNS_DEEP_STUBS)
    private PayOS payOS;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private Booking mockBooking;

    @BeforeEach
    void setUp() {
        mockBooking = new Booking();
        mockBooking.setId(1L);
        mockBooking.setTotalPrice(BigDecimal.valueOf(1000));
    }

    @Test
    void createPayment_ShouldSavePayment() {
        PaymentRequest request = new PaymentRequest();
        request.setBookingId(1L);
        request.setPaymentMethod("CASH");

        when(bookingRepository.findById(1L)).thenReturn(Optional.of(mockBooking));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            p.setId(10L);
            return p;
        });
        when(paymentMapper.toResponse(any(Payment.class))).thenReturn(new PaymentResponse());

        PaymentResponse response = paymentService.createPayment(request);

        assertNotNull(response);
        verify(paymentRepository, times(1)).save(any(Payment.class));
    }

    @Test
    void getAllPayments_ShouldQueryOnlyTheCustomersOwnRows() {
        // Trước đây là findAll() rồi lọc trong Java: một khách xem hóa đơn của
        // mình kéo cả bảng payments vào memory để trả về vài dòng.
        when(paymentRepository.findByBookingUserId(7L)).thenReturn(java.util.List.of(new Payment()));
        when(paymentMapper.toResponse(any(Payment.class))).thenReturn(new PaymentResponse());

        assertEquals(1, paymentService.getAllPayments(7L, false).size());

        verify(paymentRepository, never()).findAll();
    }

    @Test
    void getAllPayments_ShouldReturnEverythingForAdmin() {
        when(paymentRepository.findAll()).thenReturn(java.util.List.of(new Payment(), new Payment()));
        when(paymentMapper.toResponse(any(Payment.class))).thenReturn(new PaymentResponse());

        assertEquals(2, paymentService.getAllPayments(7L, true).size());

        verify(paymentRepository, never()).findByBookingUserId(any());
    }

    private Booking bookingOwnedBy(long ownerId, String status) {
        myproject.booking_tour.entity.User owner = new myproject.booking_tour.entity.User();
        owner.setId(ownerId);
        mockBooking.setUser(owner);
        mockBooking.setStatus(status);
        return mockBooking;
    }

    @Test
    void createPaymentUrl_ShouldRefuse_WhenBookingBelongsToSomeoneElse() {
        // Endpoint /api/payments/** chỉ đòi một tài khoản bất kỳ. Không có chốt
        // này thì ai cũng tạo được link thanh toán cho đơn của người khác, đọc ra
        // số tiền phải trả của họ và rải bản ghi payment rác vào đơn của họ.
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(bookingOwnedBy(7L, "CONFIRMED")));

        myproject.booking_tour.exception.BadRequestException ex = assertThrows(
                myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.createPaymentUrl(1L, 99L, false));

        assertTrue(ex.getMessage().contains("không có quyền"), ex.getMessage());
        verify(paymentRepository, never()).save(any(Payment.class));
        verifyNoInteractions(payOS);
    }

    @Test
    void createPaymentUrl_ShouldRefuse_WhenBookingAlreadyCancelled() {
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(bookingOwnedBy(7L, "CANCELLED")));

        myproject.booking_tour.exception.BadRequestException ex = assertThrows(
                myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.createPaymentUrl(1L, 7L, false));

        assertTrue(ex.getMessage().contains("đã hủy"), ex.getMessage());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createPaymentUrl_ShouldRefuse_WhenBookingAlreadyPaid() {
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(bookingOwnedBy(7L, "PAID")));

        myproject.booking_tour.exception.BadRequestException ex = assertThrows(
                myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.createPaymentUrl(1L, 7L, false));

        assertTrue(ex.getMessage().contains("đã thanh toán"), ex.getMessage());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createPaymentUrl_ShouldLetAdminPastTheOwnershipCheck() {
        // Admin tạo link hộ khách là hợp lệ; đơn chưa duyệt mới là thứ chặn nó
        // lại. Lỗi trả về phải nói về trạng thái, không phải về quyền.
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(bookingOwnedBy(7L, "PENDING")));

        myproject.booking_tour.exception.BadRequestException ex = assertThrows(
                myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.createPaymentUrl(1L, 99L, true));

        assertTrue(ex.getMessage().contains("chưa được duyệt"), ex.getMessage());
        assertFalse(ex.getMessage().contains("không có quyền"), ex.getMessage());
    }

    @Test
    void createPaymentUrl_ShouldRefuse_WhenPaymentWindowHasPassed() {
        // Scheduler chay moi gio: don qua han co the con CONFIRMED them toi mot
        // gio nua. Link tao ra trong khoang do se nhan tien cho mot don sap huy.
        Booking booking = bookingOwnedBy(7L, "CONFIRMED");
        booking.setApprovedAt(java.time.LocalDateTime.now().minusHours(25));
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));

        myproject.booking_tour.exception.BadRequestException ex = assertThrows(
                myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.createPaymentUrl(1L, 7L, false));

        assertTrue(ex.getMessage().contains("quá hạn"), ex.getMessage());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createPaymentUrl_ShouldMakeTheLinkExpireWhenThePaymentWindowCloses() {
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "returnUrl", "http://localhost/payment/success");
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "cancelUrl", "http://localhost/payment/cancel");
        java.time.LocalDateTime approvedAt = java.time.LocalDateTime.now().minusHours(3).withNano(0);
        Booking booking = bookingOwnedBy(7L, "CONFIRMED");
        booking.setApprovedAt(approvedAt);
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));
        when(entityLocker.lockForUpdate(Booking.class, 1L)).thenReturn(Optional.of(booking));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            p.setId(10L);
            return p;
        });
        vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse created =
                mock(vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse.class);
        when(created.getCheckoutUrl()).thenReturn("https://pay.payos.vn/web/abc");
        when(payOS.paymentRequests().create(any(vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest.class)))
                .thenReturn(created);

        assertEquals("https://pay.payos.vn/web/abc", paymentService.createPaymentUrl(1L, 7L, false));

        org.mockito.ArgumentCaptor<vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest> sent =
                org.mockito.ArgumentCaptor.forClass(vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest.class);
        verify(payOS.paymentRequests()).create(sent.capture());
        long expected = approvedAt.plusHours(24).atZone(java.time.ZoneId.systemDefault()).toEpochSecond();
        assertEquals(expected, sent.getValue().getExpiredAt());
    }

    private Payment pendingPayment(String orderCode) {
        Payment payment = new Payment();
        payment.setId(10L);
        payment.setOrderCode(orderCode);
        payment.setPaymentStatus("PENDING");
        payment.setBooking(bookingOwnedBy(7L, "PAID"));
        return payment;
    }

    private static vn.payos.model.webhooks.WebhookData webhookFor(long orderCode) {
        vn.payos.model.webhooks.WebhookData data = mock(vn.payos.model.webhooks.WebhookData.class);
        when(data.getOrderCode()).thenReturn(orderCode);
        lenient().when(data.getCode()).thenReturn("00");
        return data;
    }

    /**
     * Khach tao hai link cho mot don, tra qua link thu nhat (don thanh PAID),
     * roi mo trang ket qua cua link thu hai. Link thu hai chua nhan dong nao -
     * truoc day no van bi ghi SUCCESS chi vi don da PAID.
     */
    @Test
    void syncPayOSPayment_ShouldFollowTheLinksOwnStatus_NotTheBookings() {
        when(paymentRepository.findByOrderCode("1001")).thenReturn(Optional.of(pendingPayment("1001")));
        when(payOSStatusReader.statusOf("1001")).thenReturn("PENDING");

        assertEquals("PENDING", paymentService.syncPayOSPayment("1001"));

        // Hoi PayOS dung mot lan - truoc day /verify hoi hai lan.
        verify(payOSStatusReader, times(1)).statusOf("1001");

        verify(reconciliationService).applyStatus(10L, "PENDING");
        verify(paymentRepository, never()).save(any(Payment.class));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    /**
     * Webhook mang code "00" cho MOI lan chuyen khoan vao, ke ca chuyen thieu.
     * Trang thai cua link (UNDERPAID) moi la thu quyet dinh.
     */
    @Test
    void processPayOSWebhook_ShouldNotTreatCode00AsPaid_WhenLinkIsUnderpaid() {
        vn.payos.model.webhooks.Webhook webhook = new vn.payos.model.webhooks.Webhook();
        vn.payos.model.webhooks.WebhookData data = webhookFor(1001L);
        when(payOS.webhooks().verify(webhook)).thenReturn(data);
        when(paymentRepository.findByOrderCode("1001")).thenReturn(Optional.of(pendingPayment("1001")));
        when(payOSStatusReader.statusOf("1001")).thenReturn("UNDERPAID");

        paymentService.processPayOSWebhook(webhook);

        verify(reconciliationService).applyStatus(10L, "UNDERPAID");
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void processPayOSWebhook_ShouldIgnoreUnknownOrderCode() {
        vn.payos.model.webhooks.Webhook webhook = new vn.payos.model.webhooks.Webhook();
        vn.payos.model.webhooks.WebhookData data = webhookFor(123L);
        when(payOS.webhooks().verify(webhook)).thenReturn(data);
        when(paymentRepository.findByOrderCode("123")).thenReturn(Optional.empty());

        paymentService.processPayOSWebhook(webhook);

        verifyNoInteractions(reconciliationService);
    }

    // ---------- link cu, so tien

    private Payment openLink(long id, String orderCode) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setOrderCode(orderCode);
        payment.setPaymentStatus("PENDING");
        return payment;
    }

    private void givenCreatedLink(String url) {
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "returnUrl", "http://localhost/payment/success");
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "cancelUrl", "http://localhost/payment/cancel");
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            p.setId(11L);
            return p;
        });
        vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse created =
                mock(vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse.class);
        when(created.getCheckoutUrl()).thenReturn(url);
        when(payOS.paymentRequests().create(any(vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest.class)))
                .thenReturn(created);
    }

    /** Hai link song song la hai lan tra tien cho cung mot don. */
    @Test
    void createPaymentUrl_ShouldCloseTheOldLinkBeforeOpeningANewOne() {
        Booking booking = bookingOwnedBy(7L, "CONFIRMED");
        booking.setApprovedAt(java.time.LocalDateTime.now());
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));
        when(entityLocker.lockForUpdate(Booking.class, 1L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findOpenPayOSPayments(1L))
                .thenReturn(java.util.List.of(openLink(10L, "1001")), java.util.List.of());
        when(paymentRepository.findById(10L)).thenReturn(Optional.of(openLink(10L, "1001")));
        when(payOSStatusReader.statusOf("1001")).thenReturn("PENDING");
        givenCreatedLink("https://pay.payos.vn/web/new");

        assertEquals("https://pay.payos.vn/web/new", paymentService.createPaymentUrl(1L, 7L, false));

        verify(payOS.paymentRequests()).cancel(eq(1001L), anyString());
        verify(reconciliationService).applyStatus(10L, "CANCELLED");
    }

    /** Link cu vua nhan tien: ghi nhan no, khong mo them link de khach tra lan nua. */
    @Test
    void createPaymentUrl_ShouldNotOpenANewLink_WhenTheOldOneWasJustPaid() {
        Booking booking = bookingOwnedBy(7L, "CONFIRMED");
        booking.setApprovedAt(java.time.LocalDateTime.now());
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));
        when(entityLocker.lockForUpdate(Booking.class, 1L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findOpenPayOSPayments(1L)).thenReturn(java.util.List.of(openLink(10L, "1001")));
        when(paymentRepository.findById(10L)).thenReturn(Optional.of(openLink(10L, "1001")));
        when(payOSStatusReader.statusOf("1001")).thenReturn("PAID");
        when(reconciliationService.applyStatus(10L, "PAID")).thenAnswer(i -> {
            booking.setStatus("PAID");
            return true;
        });

        myproject.booking_tour.exception.BadRequestException ex = assertThrows(
                myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.createPaymentUrl(1L, 7L, false));

        assertTrue(ex.getMessage().contains("đã thanh toán"), ex.getMessage());
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createPaymentUrl_ShouldExplain_WhenAmountIsBelowTheGatewayMinimum() {
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "minAmount", 2000L);
        Booking booking = bookingOwnedBy(7L, "CONFIRMED");
        booking.setApprovedAt(java.time.LocalDateTime.now());
        booking.setTotalPrice(BigDecimal.valueOf(1500));
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));

        // Phai la 400 kem ly do, khong phai loi 500 chung chung.
        myproject.booking_tour.exception.BadRequestException ex = assertThrows(
                myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.createPaymentUrl(1L, 7L, false));

        assertTrue(ex.getMessage().contains("mức tối thiểu"), ex.getMessage());
        verifyNoInteractions(payOS);
    }

    @Test
    void createPaymentUrl_ShouldNotLeaveAnOpenPayment_WhenPayOSRefuses() {
        Booking booking = bookingOwnedBy(7L, "CONFIRMED");
        booking.setApprovedAt(java.time.LocalDateTime.now());
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(booking));
        when(entityLocker.lockForUpdate(Booking.class, 1L)).thenReturn(Optional.of(booking));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            p.setId(11L);
            return p;
        });
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "returnUrl", "http://localhost/a");
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "cancelUrl", "http://localhost/b");
        when(payOS.paymentRequests().create(any(vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest.class)))
                .thenThrow(new RuntimeException("payos down"));

        assertThrows(RuntimeException.class, () -> paymentService.createPaymentUrl(1L, 7L, false));

        verify(reconciliationService).applyStatus(11L, "FAILED");
    }

    // ---------- admin chot khoan thu thu cong

    private Payment manualPayment(String paymentStatus, String bookingStatus) {
        Payment payment = new Payment();
        payment.setId(20L);
        payment.setPaymentStatus(paymentStatus);
        payment.setBooking(bookingOwnedBy(7L, bookingStatus));
        when(paymentRepository.findById(20L)).thenReturn(Optional.of(payment));
        when(entityLocker.lockForUpdate(Booking.class, 1L)).thenReturn(Optional.of(mockBooking));
        when(entityLocker.lockForUpdate(Payment.class, 20L)).thenReturn(Optional.of(payment));
        lenient().when(paymentRepository.save(payment)).thenReturn(payment);
        return payment;
    }

    @Test
    void updatePaymentStatus_ShouldMarkTheBookingPaid() {
        Payment payment = manualPayment("PENDING", "CONFIRMED");

        paymentService.updatePaymentStatus(20L, " success ");

        assertEquals("SUCCESS", payment.getPaymentStatus());
        assertEquals("PAID", mockBooking.getStatus());
    }

    @Test
    void updatePaymentStatus_ShouldRejectUnknownStatus() {
        assertThrows(myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.updatePaymentStatus(20L, "DONE"));
        assertThrows(myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.updatePaymentStatus(20L, null));
        verifyNoInteractions(paymentRepository, entityLocker);
    }

    @Test
    void updatePaymentStatus_ShouldNeverUndoASuccessfulPayment() {
        Payment payment = manualPayment("SUCCESS", "PAID");

        assertThrows(myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.updatePaymentStatus(20L, "FAILED"));
        assertEquals("SUCCESS", payment.getPaymentStatus());
    }

    @Test
    void updatePaymentStatus_ShouldNotSkipApproval() {
        Payment payment = manualPayment("PENDING", "PENDING");

        assertThrows(myproject.booking_tour.exception.BadRequestException.class,
                () -> paymentService.updatePaymentStatus(20L, "SUCCESS"));
        assertEquals("PENDING", payment.getPaymentStatus());
        assertEquals("PENDING", mockBooking.getStatus());
    }

    @Test
    void updatePaymentStatus_ShouldRecordTheMoney_ButNotReviveACancelledBooking() {
        Payment payment = manualPayment("PENDING", "CANCELLED");

        paymentService.updatePaymentStatus(20L, "SUCCESS");

        assertEquals("SUCCESS", payment.getPaymentStatus());
        assertEquals("CANCELLED", mockBooking.getStatus());
    }
}
