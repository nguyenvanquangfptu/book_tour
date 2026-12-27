package myproject.booking_tour.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.service.BookingAutoCancelService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Predicate;

/**
 * Huy tu dong cac don giu cho qua lau: da duyet ma khach khong thanh toan dung
 * han, hoac cho duyet ma khong ai duyet.
 *
 * TRUOC DAY CO HAI BAN CUA VIEC NAY, VA CA HAI DEU HONG THEO MOT KIEU RIENG:
 *
 *   - Ban trong lop nay quet findByStatus("APPROVED"). Khong mot dong code nao
 *     trong du an dat trang thai "APPROVED" (chi co "CONFIRMED"), nen no chay
 *     moi phut de tra ve danh sach rong - vinh vien. Te hon: no set thang
 *     status = CANCELLED ma khong hoan cho, khong hoan voucher. Neu ai do
 *     "sua" chuoi trang thai cho khop, so cho se ro ri im lang.
 *
 *   - Ban trong BookingServiceImpl.autoCancelUnpaidBookings chay that, nhung
 *     dat ca vong lap trong mot @Transactional (xem BookingAutoCancelService
 *     de biet vi sao dieu do nguy hiem).
 *
 * Ban hop nhat nay giu lai phan dung cua ca hai: lop scheduler mong, khong mo
 * transaction, giao tung don cho BookingAutoCancelService xu ly rieng biet.
 *
 * KHONG CO @Transactional O DAY, VA DO LA CO Y - giong het
 * PayOSReconciliationScheduler:
 *
 *   1. Cach ly loi. Mot don hong khong keo nhung don da huy thanh cong xuong
 *      theo.
 *   2. Khong giu transaction trong luc gui email (gui mail la I/O cham).
 *   3. Loi hien ra duoc, kem so hieu don, ngay tai vong lap.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BookingScheduler {

    private final BookingRepository bookingRepository;
    private final BookingAutoCancelService autoCancelService;

    @Scheduled(fixedRate = 3600000) // moi gio
    public void cancelUnpaidBookings() {
        LocalDateTime deadline = LocalDateTime.now().minusHours(BookingAutoCancelService.PAYMENT_GRACE_HOURS);
        sweep("CONFIRMED", "qua han thanh toan", id -> autoCancelService.cancelIfStillOverdue(id, deadline));
    }

    @Scheduled(fixedRate = 3600000) // moi gio
    public void cancelUnapprovedBookings() {
        sweep("PENDING", "qua han cho duyet", autoCancelService::cancelIfApprovalOverdue);
    }

    private void sweep(String status, String reason, Predicate<Long> cancelIfOverdue) {
        List<Booking> bookings = bookingRepository.findByStatus(status);
        if (bookings.isEmpty()) {
            return;
        }

        log.info("[HuyDonQuaHan] Bat dau kiem tra {} don {}...", bookings.size(), status);

        int cancelled = 0;
        int failed = 0;

        for (Booking booking : bookings) {
            // Chi lay id o day. Moi thu khac (user, tour) deu la lien ket LAZY,
            // doc o ngoai transaction se no LazyInitializationException.
            Long bookingId = booking.getId();
            try {
                if (cancelIfOverdue.test(bookingId)) {
                    cancelled++;
                    log.info("[HuyDonQuaHan] Da huy don #{} do {}.", bookingId, reason);
                }
            } catch (Exception e) {
                // Bat o day an toan: transaction cua don nay da dong lai truoc
                // khi ngoai le den duoc cho nay, nen khong con co rollback nao
                // dinh vao cac don tiep theo.
                failed++;
                log.error("[HuyDonQuaHan] Bo qua don #{}: {}", bookingId, e.getMessage(), e);
            }
        }

        log.info("[HuyDonQuaHan] Hoan tat {}: {} don bi huy, {} loi, {} van con han.",
                status, cancelled, failed, bookings.size() - cancelled - failed);
    }
}
