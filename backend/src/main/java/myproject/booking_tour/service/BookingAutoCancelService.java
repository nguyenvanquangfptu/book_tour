package myproject.booking_tour.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.repository.EntityLocker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Huy MOT don dat tour qua han thanh toan, trong transaction cua rieng no.
 *
 * VI SAO PHAI LA MOT BEAN RIENG, KHONG PHAI MOT PHUONG THUC TRONG SCHEDULER:
 *
 * Y het ly do da duoc ghi trong PayOSReconciliationService. Ban cu cua viec nay
 * (BookingServiceImpl.autoCancelUnpaidBookings) dat ca vong lap trong MOT
 * @Transactional roi goi cancelBooking cua chinh no. Mot don gap su co - chu
 * tai khoan da bi xoa, hoac lich khoi hanh khong con - lam Spring danh dau
 * transaction dung chung la ROLLBACK-ONLY, va moi don da huy thanh cong trong
 * luot quet do bi huy sach khi commit.
 *
 * Tach ra bean rieng khien moi lan goi di qua proxy cua Spring va mo mot
 * transaction moi. Mot don hong chi lam hong chinh no.
 *
 * LUU Y: bat buoc phai la BEAN KHAC. Goi this.cancelIfStillOverdue(...) tu
 * trong cung mot lop se di thang, khong qua proxy, va @Transactional mat tac
 * dung hoan toan.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingAutoCancelService {

    /**
     * Khach co 24 gio ke tu luc don duoc duyet de hoan tat thanh toan.
     *
     * Hai noi dung con so nay va phai noi cung mot con so: BookingScheduler huy
     * don qua moc nay, va PaymentServiceImpl dat han cho link PayOS dung vao moc
     * nay - link song lau hon don thi khach van tra tien duoc vao mot don da huy.
     */
    public static final int PAYMENT_GRACE_HOURS = 24;

    /**
     * Don CHO DUYET giu cho toi da 48 gio. Truoc day khong co han nao: tac vu
     * dinh ky chi quet don CONFIRMED, nen ai cung giu het cho cua mot tour duoc
     * bang cach dat that nhieu don roi bo do.
     */
    public static final int APPROVAL_GRACE_HOURS = 48;

    /** Moc het han thanh toan cua mot don da duyet. */
    public static LocalDateTime paymentDeadlineOf(Booking booking) {
        LocalDateTime approvedTime = booking.getApprovedAt() != null
                ? booking.getApprovedAt()
                : booking.getBookingDate();
        return approvedTime == null ? null : approvedTime.plusHours(PAYMENT_GRACE_HOURS);
    }

    private final EntityLocker entityLocker;
    private final BookingService bookingService;
    private final EmailService emailService;

    /**
     * Huy don neu no VAN con qua han tai thoi diem chay.
     *
     * @param bookingId id don can kiem tra
     * @param deadline  don duoc duyet truoc moc nay thi coi la qua han
     * @return true neu don vua bi huy
     */
    @Transactional
    public boolean cancelIfStillOverdue(Long bookingId, LocalDateTime deadline) {
        Booking booking = entityLocker.lockForUpdate(Booking.class, bookingId).orElse(null);
        if (booking == null) {
            return false;
        }

        // Doc lai trang thai BEN TRONG transaction. Giua luc scheduler liet ke
        // danh sach va luc chay toi day, webhook PayOS hoac endpoint /verify co
        // the da chuyen don sang PAID - ban cu khong kiem tra lai va se huy
        // thang mot don vua duoc tra tien xong.
        if (!"CONFIRMED".equals(booking.getStatus())) {
            return false;
        }

        LocalDateTime approvedTime = booking.getApprovedAt() != null
                ? booking.getApprovedAt()
                : booking.getBookingDate();
        if (approvedTime == null || !approvedTime.isBefore(deadline)) {
            return false;
        }

        // cancelBookingBySystem la @Transactional tren mot bean khac,
        // propagation REQUIRED - no nhap vao dung transaction nay, khong mo
        // them cai moi.
        //
        // Duong he thong khong truyen id chu don vao chot kiem tra quyen de tu
        // thoa man no nua: chot do khong bao ve duoc gi, chi lam viec huy that
        // bai khi tai khoan chu don da bi xoa.
        if (!bookingService.cancelBookingBySystem(bookingId, "quá hạn thanh toán")) {
            return false;
        }

        sendAutoCancelEmail(booking, "do quá thời hạn thanh toán (" + PAYMENT_GRACE_HOURS
                + " giờ) kể từ khi được admin duyệt");
        return true;
    }

    /**
     * Huy don cho duyet da qua 48 gio, hoac ngay khoi hanh da troi qua.
     *
     * @return true neu don vua bi huy
     */
    @Transactional
    public boolean cancelIfApprovalOverdue(Long bookingId) {
        Booking booking = entityLocker.lockForUpdate(Booking.class, bookingId).orElse(null);
        // Admin co the vua duyet don nay ngay truoc khi tac vu chay toi.
        if (booking == null || !"PENDING".equals(booking.getStatus())) {
            return false;
        }

        boolean waitedTooLong = booking.getBookingDate() != null
                && booking.getBookingDate().isBefore(LocalDateTime.now().minusHours(APPROVAL_GRACE_HOURS));
        boolean departed = booking.getTravelDate() != null
                && booking.getTravelDate().isBefore(java.time.LocalDate.now());
        if (!waitedTooLong && !departed) {
            return false;
        }

        if (!bookingService.cancelBookingBySystem(bookingId, "quá hạn chờ duyệt")) {
            return false;
        }

        sendAutoCancelEmail(booking, departed
                ? "vì đã qua ngày khởi hành mà đơn chưa được duyệt"
                : "vì chưa được duyệt trong vòng " + APPROVAL_GRACE_HOURS + " giờ");
        return true;
    }

    private void sendAutoCancelEmail(Booking booking, String reason) {
        try {
            Map<String, Object> templateModel = new HashMap<>();
            templateModel.put("customerName", booking.getCustomerName() != null
                    ? booking.getCustomerName()
                    : booking.getUser().getFullName());
            templateModel.put("bookingId", "#" + booking.getId());
            templateModel.put("tourName", booking.getTourTitle());
            templateModel.put("reason", reason);

            String emailTo = booking.getCustomerEmail() != null
                    ? booking.getCustomerEmail()
                    : booking.getUser().getEmail();
            emailService.sendMessageUsingThymeleafTemplate(emailTo,
                    "Thông báo: Đơn đặt tour của bạn đã bị hủy tự động",
                    "booking-cancelled-auto", templateModel);
        } catch (Exception e) {
            // Gui mail hong khong duoc lam hong viec huy don - don da huy roi,
            // va mail thi khong co cach nao thu lai o day.
            log.error("[HuyDonQuaHan] Không gửi được email hủy đơn #{}: {}", booking.getId(), e.getMessage());
        }
    }
}
