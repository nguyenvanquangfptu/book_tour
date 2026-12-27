package myproject.booking_tour;

import myproject.booking_tour.dto.request.BookingRequest;
import myproject.booking_tour.dto.request.CartItemRequest;
import myproject.booking_tour.dto.response.BookingResponse;
import myproject.booking_tour.dto.response.DashboardStatsResponse;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Payment;
import myproject.booking_tour.entity.Review;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.TourSchedule;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.entity.Voucher;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.exception.UnauthorizedException;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.PaymentRepository;
import myproject.booking_tour.repository.ReviewRepository;
import myproject.booking_tour.repository.RoleRepository;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.TourScheduleRepository;
import myproject.booking_tour.repository.UserRepository;
import myproject.booking_tour.repository.VoucherRepository;
import myproject.booking_tour.security.ClientMetadata;
import myproject.booking_tour.service.BookingAutoCancelService;
import myproject.booking_tour.service.BookingService;
import myproject.booking_tour.service.CartService;
import myproject.booking_tour.service.DashboardService;
import myproject.booking_tour.service.EmailService;
import myproject.booking_tour.service.PayOSReconciliationService;
import myproject.booking_tour.service.RefreshTokenService;
import myproject.booking_tour.service.ReviewService;
import myproject.booking_tour.service.TourService;
import myproject.booking_tour.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Don dat tour phai dung ca khi moi thu quanh no thay doi: hai nguoi bam cung
 * luc, tour bi sua hoac bi xoa sau khi khach da tra tien.
 *
 * Chay tren database that (H2) voi transaction that. Test dung mock khong thay
 * duoc nhung loi nay: cau JOIN lam mat dong, proxy khong nap duoc va khoa dong
 * deu nam o phia database.
 */
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class BookingConsistencyTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final ClientMetadata CLIENT = new ClientMetadata("127.0.0.1", "test");

    @MockBean private EmailService emailService;

    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private TourRepository tours;
    @Autowired private VoucherRepository vouchers;
    @Autowired private BookingRepository bookings;
    @Autowired private PaymentRepository payments;
    @Autowired private ReviewRepository reviews;
    @Autowired private TourScheduleRepository schedules;
    @Autowired private BookingService bookingService;
    @Autowired private BookingAutoCancelService autoCancelService;
    @Autowired private PayOSReconciliationService reconciliationService;
    @Autowired private DashboardService dashboardService;
    @Autowired private CartService cartService;
    @Autowired private ReviewService reviewService;
    @Autowired private TourService tourService;
    @Autowired private UserService userService;
    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private TransactionTemplate tx;
    @Autowired private JdbcTemplate jdbc;

    private final LocalDate day = LocalDate.now().plusDays(10);

    private User customer() {
        int n = SEQUENCE.incrementAndGet();
        User user = new User();
        user.setUsername("consistency-" + n);
        user.setPassword("x");
        user.setEmail("consistency-" + n + "@test.com");
        user.setFullName("Khach " + n);
        user.setRole(roles.findByName("CUSTOMER").orElseThrow());
        return users.save(user);
    }

    private Tour tour(int durationDays, int price) {
        int n = SEQUENCE.incrementAndGet();
        Tour tour = new Tour();
        tour.setTitle("Tour " + n);
        tour.setSlug("consistency-tour-" + n);
        tour.setPrice(BigDecimal.valueOf(price));
        tour.setDurationDays(durationDays);
        tour.setMaxPeople(20);
        tour.setStatus("ACTIVE");
        tours.save(tour);

        TourSchedule departure = new TourSchedule();
        departure.setTour(tour);
        departure.setDepartureDate(day);
        departure.setCapacity(20);
        departure.setAvailableSlots(20);
        schedules.save(departure);
        return tour;
    }

    private Voucher voucher(double percent) {
        Voucher voucher = new Voucher();
        voucher.setCode("V" + SEQUENCE.incrementAndGet());
        voucher.setDiscountPercentage(percent);
        voucher.setValidFrom(LocalDateTime.now().minusDays(1));
        voucher.setValidUntil(LocalDateTime.now().plusDays(1));
        voucher.setUsageLimit(5);
        return vouchers.save(voucher);
    }

    private Long book(User user, Tour tour, Voucher voucher) {
        BookingRequest request = new BookingRequest();
        request.setTourId(tour.getId());
        request.setTravelDate(day);
        request.setNumberOfPeople(2);
        request.setVoucherCode(voucher == null ? null : voucher.getCode());
        return bookingService.createBooking(request, user.getId()).getId();
    }

    private void setStatus(Long bookingId, String status) {
        jdbc.update("UPDATE bookings SET status = ?, approved_at = ? WHERE id = ?",
                status, LocalDateTime.now().minusHours(30), bookingId);
    }

    private Integer slots(Tour tour, int dayOffset) {
        return schedules.findFirstByTourIdAndDepartureDate(tour.getId(), day.plusDays(dayOffset))
                .map(TourSchedule::getAvailableSlots).orElse(null);
    }

    private String statusOf(Long bookingId) {
        return bookings.findById(bookingId).map(Booking::getStatus).orElseThrow();
    }

    /**
     * Hai viec cung doc don TRUOC khi ben nao kip ghi, roi cung chay tiep.
     * "Doc truoc" cung la dieu open-in-view gay ra trong mot request that.
     */
    private List<String> race(Long bookingId, Callable<String> first, Callable<String> second) throws Exception {
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> results = List.of(first, second).stream().map(work -> pool.submit(() -> {
                try {
                    return tx.execute(status -> {
                        bookings.findById(bookingId).orElseThrow();
                        try {
                            bothHaveRead.await(10, TimeUnit.SECONDS);
                            return work.call();
                        } catch (RuntimeException e) {
                            throw e;
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    });
                } catch (BadRequestException e) {
                    return "REFUSED";
                }
            })).toList();
            return List.of(results.get(0).get(20, TimeUnit.SECONDS), results.get(1).get(20, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void cancellingTwiceAtOnce_ShouldGiveTheSeatsBackOnlyOnce() throws Exception {
        User user = customer();
        Tour tour = tour(1, 2500);
        Long id = book(user, tour, null);
        assertEquals(18, slots(tour, 0));

        Callable<String> cancel = () -> bookingService.cancelBooking(id, user.getId()).getStatus();
        List<String> results = race(id, cancel, cancel);

        assertTrue(results.contains("CANCELLED") && results.contains("REFUSED"), results.toString());
        assertEquals(20, slots(tour, 0));
    }

    /** Ai den truoc cung duoc, nhung don, tien va cho phai noi cung mot chuyen. */
    @Test
    void cancellingWhileMoneyArrives_ShouldLeaveAConsistentBooking() throws Exception {
        User user = customer();
        Tour tour = tour(1, 2500);
        Long id = book(user, tour, null);
        setStatus(id, "CONFIRMED");
        Long paymentId = pendingPayment(id);

        List<String> results = race(id,
                () -> bookingService.cancelBooking(id, user.getId()).getStatus(),
                () -> String.valueOf(reconciliationService.applyStatus(paymentId, "PAID")));

        assertEquals("SUCCESS", payments.findById(paymentId).orElseThrow().getPaymentStatus());
        if ("CANCELLED".equals(results.get(0))) {
            assertEquals("CANCELLED", statusOf(id));
            assertEquals(20, slots(tour, 0));
        } else {
            assertEquals("PAID", statusOf(id));
            assertEquals(18, slots(tour, 0));
        }
    }

    private Long pendingPayment(Long bookingId) {
        Payment payment = new Payment();
        payment.setBooking(bookings.getReferenceById(bookingId));
        payment.setAmount(BigDecimal.valueOf(5000));
        payment.setPaymentMethod("PAYOS");
        payment.setPaymentStatus("PENDING");
        payment.setOrderCode("consistency-" + SEQUENCE.incrementAndGet());
        return payments.save(payment).getId();
    }

    @Test
    void paidBooking_ShouldSurviveItsTourAndItsOwnerBeingDeleted() {
        BigDecimal revenueBefore = dashboardService.getDashboardStats().getTotalRevenue();
        User user = customer();
        Tour tour = tour(2, 900_000);
        Long id = book(user, tour, null);
        setStatus(id, "PAID");
        // Don thu hai cua cung tour: hai don dung chung mot proxy.
        setStatus(book(user, tour, null), "CANCELLED");
        Review review = new Review();
        review.setUser(user);
        review.setTour(tour);
        review.setRating(5);
        reviews.save(review);

        // Lach chot "con don chua hoan tat": xoa thang, nhu du lieu cu co the co.
        tours.softDelete(tour.getId());

        List<BookingResponse> mine = bookingService.getMyBookings(user.getId());
        assertEquals(2, mine.size());
        for (BookingResponse booking : mine) {
            assertEquals(tour.getTitle(), booking.getTourTitle());
            assertEquals(tour.getId(), booking.getTourId());
            assertNull(booking.getTourSlug());
            assertTrue(booking.isReviewed());
        }

        jdbc.update("UPDATE users SET is_deleted = true WHERE id = ?", user.getId());

        assertTrue(bookingService.getAllBookings(0, 100, "PAID").getContent().stream().anyMatch(b -> b.getId().equals(id)));
        assertFalse(reviewService.getRecentReviews().isEmpty());

        DashboardStatsResponse stats = dashboardService.getDashboardStats();
        assertEquals(0, stats.getTotalRevenue().subtract(revenueBefore).compareTo(BigDecimal.valueOf(1_800_000)));
        DashboardStatsResponse.TopTour top = stats.getTopTours().get(0);
        assertEquals(tour.getId(), top.getTourId());
        assertEquals(tour.getTitle(), top.getTourTitle());
        assertEquals(1, top.getTotalBookings());
        String thisMonth = java.time.YearMonth.now().toString();
        assertTrue(stats.getRevenueByMonth().stream().anyMatch(m -> m.getMonth().equals(thisMonth)));
    }

    /** Chi don da tra tien moi la doanh thu. */
    @Test
    void dashboard_ShouldIgnoreBookingsNobodyPaidFor() {
        DashboardStatsResponse before = dashboardService.getDashboardStats();
        User user = customer();
        setStatus(book(user, tour(1, 700_000), null), "CONFIRMED");
        book(user, tour(1, 700_000), null);

        DashboardStatsResponse after = dashboardService.getDashboardStats();

        assertEquals(0, before.getTotalRevenue().compareTo(after.getTotalRevenue()));
        assertEquals(before.getTotalBookings() + 2, after.getTotalBookings());
    }

    @Test
    void unpaidBooking_ShouldStillBeCancellable_AfterTourAndVoucherAreDeleted() {
        User user = customer();
        Tour tour = tour(2, 2500);
        Voucher voucher = voucher(10);
        Long id = book(user, tour, voucher);
        setStatus(id, "CONFIRMED");
        tours.softDelete(tour.getId());
        vouchers.deleteById(voucher.getId());

        assertTrue(bookings.findByStatus("CONFIRMED").stream().anyMatch(b -> b.getId().equals(id)),
                "tac vu dinh ky phai nhin thay don cua tour da xoa");
        assertTrue(autoCancelService.cancelIfStillOverdue(id, LocalDateTime.now().minusHours(24)));

        assertEquals("CANCELLED", statusOf(id));
        assertEquals(20, slots(tour, 0));
        assertEquals(0, jdbc.queryForObject("SELECT used_count FROM vouchers WHERE id = ?", Integer.class, voucher.getId()));
    }

    /** Mot don chi dung toi mot doan, va giu nguyen ngay ve luc dat. */
    @Test
    void booking_ShouldTouchOnlyItsOwnDeparture_EvenIfTheTourIsLaterShortened() {
        User user = customer();
        Tour tour = tour(3, 2500);
        Long id = book(user, tour, null);
        jdbc.update("UPDATE tours SET duration_days = 1 WHERE id = ?", tour.getId());

        assertEquals(18, slots(tour, 0));
        assertNull(slots(tour, 1));
        assertEquals(day.plusDays(2), bookingService.getMyBookings(user.getId()).get(0).getReturnDate());

        bookingService.cancelBooking(id, user.getId());

        assertEquals(20, slots(tour, 0));
    }

    @Test
    void deletingATour_ShouldBeRefused_WhileBookingsAreUnfinished() {
        User user = customer();
        Tour tour = tour(1, 2500);
        Long id = book(user, tour, null);

        BadRequestException refused = assertThrows(BadRequestException.class, () -> tourService.deleteTour(tour.getId()));
        assertTrue(refused.getMessage().contains("Bản nháp"), refused.getMessage());

        setStatus(id, "PAID");
        assertThrows(BadRequestException.class, () -> tourService.deleteTour(tour.getId()));

        bookingService.cancelBooking(id, adminId());
        tourService.deleteTour(tour.getId());
        assertTrue(tours.findById(tour.getId()).isEmpty());
    }

    private Long adminId() {
        return users.findByUsername("admin").orElseThrow().getId();
    }

    @Test
    void deletingAnAccount_ShouldEndItsSessionsQuietly() {
        User user = customer();
        String token = refreshTokenService.startSession(user, CLIENT).rawValue();

        userService.deleteUser(user.getId());

        assertThrows(UnauthorizedException.class, () -> refreshTokenService.rotate(token, CLIENT));
    }

    @Test
    void cart_ShouldStillOpen_AfterOneOfItsToursIsDeleted() {
        User user = customer();
        Tour gone = tour(1, 2500);
        Tour kept = tour(1, 2500);
        cartService.addToCart(user.getId(), item(gone, day));
        cartService.addToCart(user.getId(), item(kept, day));
        tours.softDelete(gone.getId());

        var items = tx.execute(status -> cartService.getCartForUser(user.getId()).getItems());

        assertEquals(List.of(kept.getId()), items.stream().map(i -> i.getTourId()).toList());
    }

    @Test
    void cart_ShouldRefuseToursThatCannotBeBooked() {
        User user = customer();
        Tour draft = tour(1, 2500);
        jdbc.update("UPDATE tours SET status = 'INACTIVE' WHERE id = ?", draft.getId());
        assertThrows(BadRequestException.class, () -> cartService.addToCart(user.getId(), item(draft, day)));

        Tour open = tour(1, 2500);
        assertThrows(BadRequestException.class,
                () -> cartService.addToCart(user.getId(), item(open, LocalDate.now().minusDays(1))));
    }

    private CartItemRequest item(Tour tour, LocalDate startDate) {
        CartItemRequest request = new CartItemRequest();
        request.setTourId(tour.getId());
        request.setGuests(1);
        request.setStartDate(startDate);
        return request;
    }

    @Test
    void freeBooking_ShouldBeDoneOnceApproved() {
        Long id = book(customer(), tour(1, 2500), voucher(100));

        bookingService.confirmBooking(id);

        assertEquals("PAID", statusOf(id));
    }
}
