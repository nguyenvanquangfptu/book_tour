package myproject.booking_tour.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Payment;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.EntityLocker;
import myproject.booking_tour.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Ghi ket qua doi soat cua MOT giao dich PayOS, trong transaction cua rieng no.
 *
 * Day la NOI DUY NHAT dich trang thai PayOS thanh trang thai payment/booking.
 * Webhook va endpoint /verify (PaymentServiceImpl) cung goi vao day. Truoc day
 * moi duong co mot ban sao rieng cua logic nay, va chung da lech nhau: ban o
 * /verify ghi SUCCESS cho mot link chua tra tien chi vi don da PAID qua link
 * khac, ban o webhook tin ma "00" hon trang thai that cua link.
 *
 * VI SAO PHAI LA MOT BEAN RIENG, KHONG PHAI MOT PHUONG THUC TRONG SCHEDULER:
 *
 * Truoc day toan bo vong lap doi soat nam trong MOT @Transactional duy nhat.
 * Khi mot payment gap su co - vi du chu tai khoan da xoa tai khoan nen
 * cancelBooking nem ResourceNotFoundException, hoac khoa lac quan cua
 * TourSchedule that bai - ngoai le do di qua ranh gioi transaction cua
 * BookingService va Spring danh dau transaction dung chung la ROLLBACK-ONLY.
 * Vong lap co bat ngoai le va chay tiep, nhung la co do khong go duoc: den luc
 * commit, MOI payment da xac nhan thanh cong trong ca luot quet deu bi huy sach,
 * kem UnexpectedRollbackException.
 *
 * Te hon nua, viec do tu lap lai: rollback huy luon ca viec danh dau payment
 * gay loi, nen no van con PENDING va lai duoc quet o lan sau, mai mai.
 *
 * Tach thanh bean rieng khien moi lan goi di qua proxy cua Spring va mo mot
 * transaction moi. Mot payment hong chi lam hong chinh no.
 *
 * LUU Y: bat buoc phai la BEAN KHAC. Goi this.applyStatus(...) tu trong cung
 * mot lop se di thang, khong qua proxy, va @Transactional mat tac dung hoan toan.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PayOSReconciliationService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final EntityLocker entityLocker;

    /**
     * Dong bo trang thai cua mot payment theo dieu PayOS noi.
     *
     * @param paymentId   id trong bang payments
     * @param payOSStatus trang thai doc duoc tu PayOS (xem PayOSStatusReader)
     * @return true neu co thay doi duoc ghi xuong database
     */
    @Transactional
    public boolean applyStatus(Long paymentId, String payOSStatus) {
        Payment found = paymentRepository.findById(paymentId).orElse(null);
        if (found == null) {
            return false;
        }

        // Khoa booking truoc, payment sau (xem EntityLocker), roi moi doc trang
        // thai. Giua luc scheduler liet ke danh sach va luc chay toi day,
        // webhook hoac /verify co the da xu ly xong payment nay, va khach co
        // the dang huy chinh don nay.
        Booking booking = entityLocker.lockForUpdate(Booking.class, found.getBooking().getId()).orElseThrow();
        Payment payment = entityLocker.lockForUpdate(Payment.class, paymentId).orElseThrow();
        String current = payment.getPaymentStatus();

        if ("PAID".equals(payOSStatus)) {
            if ("SUCCESS".equals(current)) {
                return false;
            }
            return recordMoney(payment, booking);
        }

        if (!"PENDING".equals(current)) {
            return false;
        }

        // Link hong chi noi len dieu gi do ve LINK, khong phai ve don. Truoc day
        // cho nay huy luon don: khach bam "Huy" tren trang PayOS de quay lai
        // chon ngan hang khac la mat cho, du con nguyen han 24 gio. Huy don qua
        // han la viec cua BookingAutoCancelService.
        if (DEAD_LINK_STATUSES.contains(payOSStatus)) {
            payment.setPaymentStatus("FAILED");
            payment.setPaymentDate(LocalDateTime.now());
            paymentRepository.save(payment);
            log.info("[DoiSoat] Payment {} (orderCode {}) cua don #{}: link {} -> FAILED, don giu nguyen {}",
                    paymentId, payment.getOrderCode(), booking.getId(), payOSStatus, booking.getStatus());
            return true;
        }

        // Cac trang thai khac (PENDING, PROCESSING, UNDERPAID...): chua ket luan
        // duoc, de yen.
        return false;
    }

    private static final java.util.Set<String> DEAD_LINK_STATUSES =
            java.util.Set.of("CANCELLED", "EXPIRED", "FAILED");

    /**
     * Tien da vao that, nen payment luon ghi SUCCESS - day la ban ghi duy nhat
     * cho biet khach da tra. Ke ca payment da bi ghi FAILED truoc do: PayOS noi
     * da nhan tien thi loi PayOS la dung.
     */
    private boolean recordMoney(Payment payment, Booking booking) {
        payment.setPaymentStatus("SUCCESS");
        payment.setPaymentDate(LocalDateTime.now());
        paymentRepository.save(payment);

        // KHONG duoc hoi sinh mot don da huy. Luc huy (qua han thanh toan, khach
        // tu huy, admin huy) so cho cua moi ngay tour va luot voucher da duoc
        // tra lai, va co the da co nguoi khac dat mat. Lat don sang PAID la ban
        // vuot suc chua. Xep lai cho hay hoan tien phai do nguoi that quyet dinh.
        if ("CANCELLED".equals(booking.getStatus())) {
            log.error("[DoiSoat] Payment {} (orderCode {}) DA NHAN TIEN nhung don #{} da bi huy truoc do. "
                            + "Khong tu mo lai don - can xu ly hoan tien hoac xep lai cho thu cong.",
                    payment.getId(), payment.getOrderCode(), booking.getId());
            return true;
        }

        // Khach mo hai link cho cung mot don va tra ca hai. Truoc day lan thu
        // hai duoc ghi SUCCESS im lang nhu mot giao dich binh thuong.
        if ("PAID".equals(booking.getStatus())) {
            log.error("[DoiSoat] Payment {} (orderCode {}) DA NHAN TIEN nhung don #{} da duoc thanh toan truoc do. "
                            + "Khach tra HAI LAN - can hoan lai mot khoan.",
                    payment.getId(), payment.getOrderCode(), booking.getId());
            return true;
        }

        booking.setStatus("PAID");
        bookingRepository.save(booking);
        log.info("[DoiSoat] Payment {} (orderCode {}) da thanh toan -> SUCCESS",
                payment.getId(), payment.getOrderCode());
        return true;
    }
}
