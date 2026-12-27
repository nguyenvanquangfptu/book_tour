package myproject.booking_tour.service;

import myproject.booking_tour.dto.request.BookingRequest;
import myproject.booking_tour.dto.request.CartItemRequest;
import myproject.booking_tour.dto.request.OpenDeparturesRequest;
import myproject.booking_tour.dto.request.UpdateDepartureRequest;
import myproject.booking_tour.dto.response.CartItemResponse;
import myproject.booking_tour.dto.response.DepartureResponse;
import myproject.booking_tour.dto.response.TourResponse;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.exception.ResourceNotFoundException;
import myproject.booking_tour.repository.RoleRepository;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Moi ngay khoi hanh la mot doan rieng. Chay tren database that (H2) voi transaction that. */
@SpringBootTest(properties = "spring.jpa.show-sql=false")
class DepartureServiceTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @MockBean private EmailService emailService;

    @Autowired private DepartureService departures;
    @Autowired private BookingService bookingService;
    @Autowired private CartService cartService;
    @Autowired private TourService tourService;
    @Autowired private TourRepository tours;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private TransactionTemplate tx;
    @Autowired private JdbcTemplate jdbc;

    private final LocalDate day = DepartureService.today().plusDays(10);

    private User customer() {
        int n = SEQUENCE.incrementAndGet();
        User user = new User();
        user.setUsername("departure-" + n);
        user.setPassword("x");
        user.setEmail("departure-" + n + "@test.com");
        user.setFullName("Khach " + n);
        user.setRole(roles.findByName("CUSTOMER").orElseThrow());
        return users.save(user);
    }

    private Tour threeDayTour() {
        int n = SEQUENCE.incrementAndGet();
        Tour tour = new Tour();
        tour.setTitle("Departure tour " + n);
        tour.setSlug("departure-tour-" + n);
        tour.setPrice(BigDecimal.valueOf(2500));
        tour.setDurationDays(3);
        tour.setMaxPeople(20);
        tour.setStatus("ACTIVE");
        return tours.save(tour);
    }

    private DepartureService.OpenResult open(Tour tour, LocalDate from, LocalDate to, Integer capacity) {
        OpenDeparturesRequest request = new OpenDeparturesRequest();
        request.setFrom(from);
        request.setTo(to);
        request.setWeekdays(Set.of(DayOfWeek.values()));
        request.setCapacity(capacity);
        return departures.openDepartures(tour.getId(), request);
    }

    private Long book(Tour tour, LocalDate date, int people) {
        BookingRequest request = new BookingRequest();
        request.setTourId(tour.getId());
        request.setTravelDate(date);
        request.setNumberOfPeople(people);
        return bookingService.createBooking(request, customer().getId()).getId();
    }

    private String refusal(Tour tour, LocalDate date, int people) {
        return assertThrows(BadRequestException.class, () -> book(tour, date, people)).getMessage();
    }

    private DepartureResponse on(Tour tour, LocalDate date) {
        return departures.getDepartures(tour.getId()).stream()
                .filter(d -> d.getDepartureDate().equals(date)).findFirst().orElseThrow();
    }

    private DepartureResponse change(Tour tour, LocalDate date, int capacity, String status) {
        UpdateDepartureRequest request = new UpdateDepartureRequest();
        request.setCapacity(capacity);
        request.setStatus(status);
        return departures.updateDeparture(tour.getId(), on(tour, date).getId(), request);
    }

    /** Ly do doi sang doan rieng: truoc day doan 10/1 kin la 11/1 va 12/1 cung het cho. */
    @Test
    void aFullDeparture_ShouldNotAffectTheNextDay() {
        Tour tour = threeDayTour();
        open(tour, day, day.plusDays(1), 4);

        book(tour, day, 4);

        assertEquals(0, on(tour, day).getAvailableSlots());
        assertFalse(on(tour, day).isBookable());
        assertEquals(4, on(tour, day.plusDays(1)).getAvailableSlots());
        assertEquals(day.plusDays(2), on(tour, day).getReturnDate());
        book(tour, day.plusDays(1), 4);
    }

    /** Hai khach cung thay con 3 cho va cung dat 2: chi mot nguoi duoc. */
    @Test
    void twoCustomersRacingForTheLastSeats_ShouldNotOversell() throws Exception {
        Tour tour = threeDayTour();
        open(tour, day, day, 3);
        CyclicBarrier bothHaveLooked = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> results = IntStream.range(0, 2).mapToObj(i -> pool.submit(() -> {
                try {
                    return tx.execute(status -> {
                        assertNull(departures.problemWith(tour.getId(), day, 2));
                        try {
                            bothHaveLooked.await(10, TimeUnit.SECONDS);
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                        return "BOOKED " + book(tour, day, 2);
                    });
                } catch (BadRequestException e) {
                    return e.getMessage();
                }
            })).toList();
            String first = results.get(0).get(20, TimeUnit.SECONDS);
            String second = results.get(1).get(20, TimeUnit.SECONDS);

            assertTrue(first.startsWith("BOOKED") ^ second.startsWith("BOOKED"), first + " / " + second);
            assertTrue((first + second).contains("chỉ còn 1 chỗ trống"), first + " / " + second);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, on(tour, day).getAvailableSlots());
    }

    @Test
    void booking_ShouldSayWhyADateCannotBeBooked() {
        Tour tour = threeDayTour();
        open(tour, DepartureService.today(), day, 5);
        change(tour, day, 5, "CLOSED");

        assertTrue(refusal(tour, day.plusDays(1), 1).contains("không có đoàn khởi hành"));
        assertTrue(refusal(tour, day, 1).contains("đã ngừng nhận khách"));
        assertTrue(refusal(tour, DepartureService.today().plusDays(2), 1).contains("đặt trước ít nhất 3 ngày"));
        assertTrue(refusal(tour, DepartureService.today().minusDays(1), 1).contains("quá khứ"));
        assertTrue(refusal(tour, day.minusDays(1), 6).contains("chỉ còn 5 chỗ trống"));
        // Dung 3 ngay truoc thi van nhan.
        book(tour, DepartureService.today().plusDays(3), 1);
    }

    @Test
    void capacity_ShouldNotGoBelowWhatIsSold() {
        Tour tour = threeDayTour();
        open(tour, day, day, 10);
        book(tour, day, 4);

        assertTrue(assertThrows(BadRequestException.class, () -> change(tour, day, 3, "OPEN"))
                .getMessage().contains("đã bán 4 chỗ"));
        assertEquals(0, change(tour, day, 4, "OPEN").getAvailableSlots());
        assertEquals(8, change(tour, day, 12, "OPEN").getAvailableSlots());
    }

    /** Dong doan khong dung toi don da co, va khach huy thi cho van ve dung doan. */
    @Test
    void cancelling_ShouldReturnSeatsToAClosedDeparture() {
        Tour tour = threeDayTour();
        open(tour, day, day, 10);
        Long id = book(tour, day, 4);
        change(tour, day, 10, "CLOSED");

        bookingService.cancelBookingBySystem(id, "test");

        assertEquals(10, on(tour, day).getAvailableSlots());
        assertEquals("CLOSED", on(tour, day).getStatus());
    }

    @Test
    void openDepartures_ShouldOpenChosenWeekdays_AndLeaveExistingOnesAlone() {
        Tour tour = threeDayTour();
        LocalDate monday = day.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY));
        open(tour, monday, monday, 7);
        OpenDeparturesRequest request = new OpenDeparturesRequest();
        request.setFrom(monday);
        request.setTo(monday.plusDays(13));
        request.setWeekdays(Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));

        DepartureService.OpenResult result = departures.openDepartures(tour.getId(), request);

        assertEquals(new DepartureService.OpenResult(3, 1), result);
        assertEquals(List.of(monday, monday.plusDays(4), monday.plusDays(7), monday.plusDays(11)),
                departures.getDepartures(tour.getId()).stream().map(DepartureResponse::getDepartureDate).toList());
        assertEquals(7, on(tour, monday).getCapacity(), "doan da co khong bi ghi de");
        assertEquals(20, on(tour, monday.plusDays(4)).getCapacity(), "mac dinh lay so khach toi da cua tour");
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action = 'OPEN_DEPARTURES' AND entity_id = ?",
                Integer.class, tour.getId()));
    }

    @Test
    void openDepartures_ShouldRefuseRangesThatMakeNoSense() {
        Tour tour = threeDayTour();
        assertThrows(BadRequestException.class, () -> open(tour, day, day.minusDays(1), 5));
        assertThrows(BadRequestException.class, () -> open(tour, DepartureService.today().minusDays(1), day, 5));
        assertThrows(BadRequestException.class, () -> open(tour, day, day.plusDays(400), 5));

        OpenDeparturesRequest noMatch = new OpenDeparturesRequest();
        noMatch.setFrom(day);
        noMatch.setTo(day);
        noMatch.setWeekdays(Set.of(day.plusDays(1).getDayOfWeek()));
        assertThrows(BadRequestException.class, () -> departures.openDepartures(tour.getId(), noMatch));
    }

    @Test
    void deleting_ShouldBeRefused_OnceSomeoneHasBooked() {
        Tour tour = threeDayTour();
        open(tour, day, day.plusDays(1), 10);
        // Don da huy van con khoa ngoai tro toi doan.
        bookingService.cancelBookingBySystem(book(tour, day, 1), "test");

        assertThrows(BadRequestException.class, () -> departures.deleteDeparture(tour.getId(), on(tour, day).getId()));
        departures.deleteDeparture(tour.getId(), on(tour, day.plusDays(1)).getId());

        assertEquals(1, departures.getDepartures(tour.getId()).size());
    }

    /** Doan cua tour khac khong sua duoc qua duong dan cua tour nay. */
    @Test
    void departures_ShouldOnlyBeReachableThroughTheirOwnTour() {
        Tour tour = threeDayTour();
        open(tour, day, day, 10);
        Long id = on(tour, day).getId();

        assertThrows(ResourceNotFoundException.class, () -> departures.deleteDeparture(threeDayTour().getId(), id));
    }

    @Test
    void customers_ShouldSeeOnlyDeparturesTheyCanStillChoose() {
        Tour tour = threeDayTour();
        open(tour, DepartureService.today(), day, 5);
        change(tour, day, 5, "CLOSED");
        book(tour, day.minusDays(1), 5);

        List<DepartureResponse> visible = departures.getOpenDepartures(tour.getId());

        assertEquals(DepartureService.earliestBookableDate(), visible.get(0).getDepartureDate());
        DepartureResponse last = visible.get(visible.size() - 1);
        assertEquals(day.minusDays(1), last.getDepartureDate(), "doan het cho van hien de khach thay la da het");
        assertFalse(last.isBookable());

        jdbc.update("UPDATE tours SET status = 'INACTIVE' WHERE id = ?", tour.getId());
        assertThrows(ResourceNotFoundException.class, () -> departures.getOpenDepartures(tour.getId()));
    }

    private Optional<TourResponse> found(Tour tour, LocalDate departFrom, LocalDate returnBy, Integer guests) {
        return tourService.searchAndFilterTours(null, null, departFrom, returnBy, guests, null, null, null, null, null,
                0, 100, "id", "DESC").getContent().stream().filter(t -> t.getId().equals(tour.getId())).findFirst();
    }

    @Test
    void search_ShouldFindToursWithADepartureThatFitsTheTrip() {
        Tour tour = threeDayTour();
        assertNull(found(tour, null, null, null).orElseThrow().getNextDeparture(), "chua mo lich van hien trong danh sach");
        assertTrue(found(tour, null, null, 1).isEmpty());

        open(tour, day, day, 4);
        open(tour, day.plusDays(20), day.plusDays(20), 10);

        // Di ngay "day", ve "day + 2": vua khit khoang nay.
        assertEquals(day, found(tour, day, day.plusDays(2), 4).orElseThrow().getNextDeparture());
        assertTrue(found(tour, day, day.plusDays(1), 1).isEmpty(), "ve sau ngay khach phai ve");
        assertTrue(found(tour, day.plusDays(1), day.plusDays(10), 1).isEmpty(), "khong co doan nao trong khoang");
        // Du cho nam o doan KHAC doan dung ngay: khong duoc ghep hai doan lai.
        assertTrue(found(tour, day, day.plusDays(2), 5).isEmpty());
        assertTrue(found(tour, null, null, 5).isPresent());

        book(tour, day, 4);
        assertEquals(day.plusDays(20), found(tour, null, null, null).orElseThrow().getNextDeparture());
    }

    @Test
    void readingAnEmptyCart_ShouldNotCreateOne() {
        User user = customer();

        assertTrue(cartService.getCartForUser(user.getId()).getItems().isEmpty());

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM carts WHERE user_id = ?", Integer.class, user.getId()));
    }

    @Test
    void cart_ShouldFollowTheSameRules_AndFlagItemsThatStoppedBeingBookable() {
        Tour tour = threeDayTour();
        open(tour, day, day, 3);
        User user = customer();
        CartItemRequest request = new CartItemRequest();
        request.setTourId(tour.getId());
        request.setStartDate(day);
        request.setGuests(2);
        CartItemResponse item = cartService.addToCart(user.getId(), request).getItems().get(0);
        assertEquals(day.plusDays(2), item.getReturnDate());
        assertNull(item.getUnavailableReason());

        assertThrows(BadRequestException.class, () -> cartService.addToCart(user.getId(), request), "2 + 2 > 3");

        change(tour, day, 3, "CLOSED");
        item = tx.execute(status -> cartService.getCartForUser(user.getId()).getItems().get(0));
        assertTrue(item.getUnavailableReason().contains("đã ngừng nhận khách"));
    }
}
