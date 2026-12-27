package myproject.booking_tour.service.impl;

import myproject.booking_tour.dto.request.PaymentRequest;
import myproject.booking_tour.dto.response.PaymentResponse;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Payment;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.exception.ResourceNotFoundException;
import myproject.booking_tour.mapper.PaymentMapper;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.EntityLocker;
import myproject.booking_tour.repository.PaymentRepository;
import myproject.booking_tour.service.PayOSReconciliationService;
import myproject.booking_tour.service.PayOSStatusReader;
import myproject.booking_tour.service.PaymentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final PaymentMapper paymentMapper;
    private final PayOSReconciliationService reconciliationService;
    private final PayOSStatusReader payOSStatusReader;
    private final EntityLocker entityLocker;
    private final TransactionTemplate transactionTemplate;
    private final vn.payos.PayOS payOS;

    /**
     * Ghi nhan mot khoan thanh toan thu cong (vi du khach tra tien mat tai van
     * phong). CHI ADMIN duoc goi - xem SecurityConfig.
     *
     * Truoc day endpoint POST /api/payments nam chung trong /api/payments/**
     * (chi doi mot tai khoan bat ky) va phuong thuc nay khong he doc toi danh
     * tinh nguoi goi: bat cu khach hang nao cung tao duoc ban ghi payment tren
     * don cua nguoi khac, va doc duoc so tien phai tra cua ho qua truong amount
     * trong response.
     */
    @Override
    @Transactional
    public PaymentResponse createPayment(PaymentRequest request) {
        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + request.getBookingId()));

        if ("CANCELLED".equals(booking.getStatus())) {
            throw new BadRequestException("Không thể ghi nhận thanh toán cho đơn đã hủy.");
        }

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(booking.getTotalPrice());
        payment.setPaymentMethod(request.getPaymentMethod());
        payment.setPaymentStatus("PENDING");
        payment.setPaymentDate(LocalDateTime.now());

        Payment saved = paymentRepository.save(payment);
        return paymentMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long id, Long userId, boolean isAdmin) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment invoice not found with id: " + id));
        if (!isAdmin && !payment.getBooking().getUser().getId().equals(userId)) {
            throw new BadRequestException("Bạn không có quyền xem hóa đơn thanh toán này!");
        }
        return paymentMapper.toResponse(payment);
    }

    private static final Set<String> PAYMENT_STATUSES = Set.of("PENDING", "SUCCESS", "FAILED");

    /**
     * Admin chot ket qua mot khoan thu thu cong.
     *
     * Truoc day chuoi status di thang tu query string vao database: go sai thi
     * thanh 500, ha SUCCESS ve FAILED cung duoc, va don dat tour khong he doi
     * trang thai - khach da tra tien mat van bi huy sau 24 gio.
     *
     * SUCCESS va FAILED la diem cuoi. Ghi nham FAILED thi tao mot khoan moi,
     * khong sua lai khoan cu.
     */
    @Override
    @Transactional
    public PaymentResponse updatePaymentStatus(Long id, String status) {
        String target = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!PAYMENT_STATUSES.contains(target)) {
            throw new BadRequestException("Trạng thái thanh toán không hợp lệ. Chỉ nhận PENDING, SUCCESS hoặc FAILED.");
        }

        Payment found = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment invoice not found with id: " + id));
        Booking booking = entityLocker.lockForUpdate(Booking.class, found.getBooking().getId()).orElseThrow();
        Payment payment = entityLocker.lockForUpdate(Payment.class, id).orElseThrow();

        String current = payment.getPaymentStatus();
        if (target.equals(current)) {
            return paymentMapper.toResponse(payment);
        }
        if (!"PENDING".equals(current)) {
            throw new BadRequestException("Không thể đổi trạng thái thanh toán từ " + current + " sang " + target + ".");
        }

        if ("SUCCESS".equals(target)) {
            markBookingPaid(booking, payment);
        }
        payment.setPaymentStatus(target);
        payment.setPaymentDate(LocalDateTime.now());
        return paymentMapper.toResponse(paymentRepository.save(payment));
    }

    private void markBookingPaid(Booking booking, Payment payment) {
        switch (booking.getStatus()) {
            case "CONFIRMED" -> {
                booking.setStatus("PAID");
                bookingRepository.save(booking);
            }
            // Cung quy tac voi PayOSReconciliationService: ghi nhan tien, nhung
            // khong tu mo lai don - cho co the da ban cho nguoi khac.
            case "CANCELLED" -> log.error("Payment {} duoc ghi nhan THANH CONG nhung don #{} da bi huy. "
                    + "Can hoan tien hoac xep lai cho thu cong.", payment.getId(), booking.getId());
            case "PAID" -> throw new BadRequestException("Đơn đặt tour này đã được thanh toán.");
            default -> throw new BadRequestException(
                    "Đơn đặt tour chưa được duyệt. Hãy duyệt đơn trước khi ghi nhận thanh toán.");
        }
    }

    /**
     * Truoc day day la findAll() roi loc trong Java: mot khach xem hoa don cua
     * minh keo CA BANG payments vao memory de tra ve vai dong. Loc dung, nhung
     * chi dung cho toi khi bang lon len.
     */
    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllPayments(Long userId, boolean isAdmin) {
        List<Payment> payments = isAdmin
                ? paymentRepository.findAll()
                : paymentRepository.findByBookingUserId(userId);
        return payments.stream()
                .map(paymentMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Long getPaymentOwnerUserIdByOrderCode(String orderCode) {
        return paymentRepository.findByOrderCode(orderCode)
                .map(p -> p.getBooking().getUser().getId())
                .orElse(null);
    }

    // getPaymentsByBookingId da duoc go bo: khong controller nao goi toi no, va
    // ban than no khong co chot kiem tra quyen so huu - de nguyen thi chi cho
    // ai do noi no vao mot endpoint moi la thanh lo hong.


    @Value("${payos.return-url}")
    private String returnUrl;

    @Value("${payos.cancel-url}")
    private String cancelUrl;

    /** So tien nho nhat ma cong thanh toan nhan. */
    @Value("${payos.min-amount:2000}")
    private long minAmount;

    private String describeStatus(String status) {
        if ("PENDING".equals(status)) return "chưa được duyệt";
        if ("PAID".equals(status)) return "đã thanh toán";
        if ("CANCELLED".equals(status)) return "đã hủy";
        return "ở trạng thái hiện tại";
    }

    private record PayableBooking(LocalDateTime deadline, long amount) {
    }

    private record NewPayment(Long paymentId, long orderCode, PayableBooking booking) {
    }

    /**
     * Tao link thanh toan PayOS cho MOT booking.
     *
     * Truoc day phuong thuc nay khong he doc toi danh tinh nguoi goi: bat cu ai
     * co mot tai khoan CUSTOMER deu goi duoc voi bookingId cua nguoi khac, doc
     * ra so tien phai tra cua ho, va rai ban ghi payment rac vao don hang cua
     * ho. Day dung la lo hong da khien GET /api/payments/payos-callback bi go
     * bo (xem PaymentController) - chi khac la no van con o day.
     *
     * KHONG @Transactional: moi lenh hoi PayOS la mot request HTTP dong bo,
     * khong duoc giu transaction (va khoa dong) trong luc cho. Moi buoc ghi mo
     * mot transaction ngan rieng qua transactionTemplate.
     */
    @Override
    public String createPaymentUrl(Long bookingId, Long userId, boolean isAdmin) {
        List<Long> openPaymentIds = transactionTemplate.execute(tx -> {
            Booking booking = bookingRepository.findById(bookingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
            assertPayable(booking, userId, isAdmin);
            return paymentRepository.findOpenPayOSPayments(bookingId).stream().map(Payment::getId).toList();
        });

        // Moi don chi duoc co MOT link con mo. De nhieu link song song thi khach
        // tra duoc hai lan cho cung mot don.
        openPaymentIds.forEach(this::closeOpenLink);

        NewPayment created = transactionTemplate.execute(tx -> {
            Booking booking = entityLocker.lockForUpdate(Booking.class, bookingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
            // Kiem tra lai sau khi khoa: trong luc dong link cu, don co the da bi
            // huy, hoac chinh link cu vua nhan tien.
            PayableBooking payable = assertPayable(booking, userId, isAdmin);
            if (!paymentRepository.findOpenPayOSPayments(bookingId).isEmpty()) {
                throw new BadRequestException("Link thanh toán đang được tạo. Vui lòng thử lại sau giây lát.");
            }

            Payment payment = new Payment();
            payment.setBooking(booking);
            payment.setAmount(BigDecimal.valueOf(payable.amount()));
            payment.setPaymentMethod("PAYOS");
            payment.setPaymentStatus("PENDING");
            payment.setPaymentDate(LocalDateTime.now());
            Payment saved = paymentRepository.save(payment);

            // Use a unique orderCode combining timestamp and payment ID to avoid PayOS duplicates
            long orderCode = Long.parseLong(String.valueOf(System.currentTimeMillis() / 1000) + String.format("%04d", saved.getId() % 10000));
            saved.setOrderCode(String.valueOf(orderCode));
            paymentRepository.save(saved);
            return new NewPayment(saved.getId(), orderCode, payable);
        });

        try {
            return requestCheckoutUrl(bookingId, created);
        } catch (Exception e) {
            // Link khong tao duoc thi ban ghi nay khong bao gio co tien vao. De
            // PENDING thi lan bam sau bi chan vi "con link dang mo".
            reconciliationService.applyStatus(created.paymentId(), "FAILED");
            throw new RuntimeException("Error creating PayOS payment link: " + e.getMessage(), e);
        }
    }

    /**
     * Chi don DA DUOC DUYET va con han moi cho thanh toan. Khong co chot nay thi
     * tao duoc link cho don da huy hoac da tra tien roi, va tien vao thi khong
     * biet ghi vao dau.
     */
    private PayableBooking assertPayable(Booking booking, Long userId, boolean isAdmin) {
        if (!isAdmin && !booking.getUser().getId().equals(userId)) {
            throw new BadRequestException("Bạn không có quyền thanh toán cho đơn đặt tour này!");
        }

        if (!"CONFIRMED".equals(booking.getStatus())) {
            throw new BadRequestException("Không thể tạo link thanh toán cho đơn "
                    + describeStatus(booking.getStatus()) + ".");
        }

        // Link PayOS khong duoc song lau hon han thanh toan cua don. Truoc day
        // link tao ra khong co expiredAt nen mo vo thoi han, trong khi
        // BookingScheduler huy don sau 24 gio va tra lai so cho. Khach mo lai
        // link cu va chuyen khoan van thanh cong - tien vao mot don da huy, cho
        // co the da ban cho nguoi khac.
        //
        // Scheduler chay moi gio, nen mot don co the con CONFIRMED them toi mot
        // gio sau khi qua han; khong tao link cho don o khoang do.
        LocalDateTime deadline = myproject.booking_tour.service.BookingAutoCancelService.paymentDeadlineOf(booking);
        if (deadline != null && !deadline.isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Đơn đặt tour đã quá hạn thanh toán và sẽ bị hủy tự động.");
        }

        // PayOS chi nhan so nguyen. Gia trong database da duoc bo 3 so 0 so voi
        // gia goc (2.500.000 -> 2.500) va do CHINH LA so tien duoc thu - khong
        // nhan lai 1000 o day.
        BigDecimal amount = booking.getTotalPrice().setScale(0, RoundingMode.HALF_UP);
        if (amount.compareTo(BigDecimal.valueOf(minAmount)) < 0) {
            throw new BadRequestException("Số tiền cần trả (" + amount.toPlainString()
                    + " VNĐ) thấp hơn mức tối thiểu " + minAmount
                    + " VNĐ của cổng thanh toán. Vui lòng liên hệ bộ phận hỗ trợ.");
        }
        return new PayableBooking(deadline, amount.longValueExact());
    }

    /** Dong mot link cu truoc khi mo link moi. Goi NGOAI moi transaction. */
    private void closeOpenLink(Long paymentId) {
        String orderCode = paymentRepository.findById(paymentId).map(Payment::getOrderCode).orElseThrow();
        String status;
        try {
            status = payOSStatusReader.statusOf(orderCode);
        } catch (vn.payos.exception.NotFoundException e) {
            // Ung dung sap giua luc luu ban ghi va luc tao link: PayOS khong he
            // biet don hang nay. Khong dong no lai thi khach bi chan mai.
            status = "FAILED";
        }

        if ("PENDING".equals(status)) {
            payOS.paymentRequests().cancel(Long.valueOf(orderCode), "Khach tao link thanh toan moi");
            status = "CANCELLED";
        } else if ("UNDERPAID".equals(status) || "PROCESSING".equals(status)) {
            throw new BadRequestException("Link thanh toán trước của đơn này đang xử lý hoặc đã nhận một phần tiền. "
                    + "Vui lòng đợi ít phút, hoặc liên hệ bộ phận hỗ trợ nếu bạn đã chuyển thiếu.");
        }
        reconciliationService.applyStatus(paymentId, status);
    }

    private String requestCheckoutUrl(Long bookingId, NewPayment created) {
        long amount = created.booking().amount();
        LocalDateTime deadline = created.booking().deadline();

        vn.payos.model.v2.paymentRequests.PaymentLinkItem item = vn.payos.model.v2.paymentRequests.PaymentLinkItem.builder()
                .name("Thanh toan Booking #" + bookingId)
                .quantity(1)
                .price(amount)
                .build();

        vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest paymentData = vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest.builder()
                .orderCode(created.orderCode())
                .amount(amount)
                .description("Thanh toan don " + bookingId)
                .returnUrl(returnUrl)
                .cancelUrl(cancelUrl)
                .items(java.util.List.of(item))
                .expiredAt(deadline != null
                        ? deadline.atZone(java.time.ZoneId.systemDefault()).toEpochSecond()
                        : null)
                .build();

        return payOS.paymentRequests().create(paymentData).getCheckoutUrl();
    }

    /**
     * Doi chieu mot payment voi PayOS theo orderCode - trang PaymentSuccess goi
     * qua /verify.
     *
     * Hoi PayOS DUNG MOT LAN, ngoai transaction. Viec dich trang thai PayOS
     * thanh trang thai payment/booking nam het o
     * PayOSReconciliationService.applyStatus: khach tao hai link cho cung mot
     * don, tra qua link thu nhat, roi mo trang ket qua cua link thu hai - link
     * thu hai phai theo trang thai CUA CHINH NO, khong theo trang thai don.
     */
    @Override
    public String syncPayOSPayment(String orderCode) {
        Payment payment = paymentRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with orderCode: " + orderCode));
        String status = payOSStatusReader.statusOf(orderCode);
        reconciliationService.applyStatus(payment.getId(), status);
        return status;
    }

    @Override
    public void processPayOSWebhook(vn.payos.model.webhooks.Webhook webhookBody) {
        vn.payos.model.webhooks.WebhookData data;
        try {
            // Xac thuc chu ky: that bai o day la loi VINH VIEN (payload gia mao / sai dinh dang),
            // gui lai bao nhieu lan cung khong the thanh cong.
            data = payOS.webhooks().verify(webhookBody);
        } catch (Exception e) {
            throw new myproject.booking_tour.exception.WebhookVerificationException(
                    "Chu ky webhook PayOS khong hop le", e);
        }

        // Tu day tro di moi loi (DB, mang, PayOS API) deu la loi TAM THOI:
        // de exception nem ra ngoai de controller tra 5xx va PayOS retry.
        String orderCode = String.valueOf(data.getOrderCode());
        Payment payment = paymentRepository.findByOrderCode(orderCode).orElse(null);
        if (payment == null) {
            return;
        }

        // Chi trang thai cua LINK moi noi duoc don da tra du hay chua. Truoc day
        // dieu kien la "PAID".equals(status) || "00".equals(data.getCode()), ma
        // "00" chi noi rang MOT lan chuyen khoan da vao: khach chuyen thieu thi
        // link o trang thai UNDERPAID, webhook van mang "00", va don duoc danh
        // dau PAID voi so tien chua du. Neu link chua kip chuyen sang PAID thi
        // /verify hoac luot doi soat 30 phut se ghi nhan sau.
        reconciliationService.applyStatus(payment.getId(), payOSStatusReader.statusOf(orderCode));
    }
}
