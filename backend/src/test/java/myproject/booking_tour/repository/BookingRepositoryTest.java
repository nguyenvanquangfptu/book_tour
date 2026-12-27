package myproject.booking_tour.repository;

import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Role;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BookingRepositoryTest {

    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private TourRepository tourRepository;

    private User testUser;
    private Tour testTour;

    @BeforeEach
    void setUp() {
        Role role = new Role();
        role.setName("ROLE_USER");
        roleRepository.save(role);

        testUser = new User();
        testUser.setUsername("testuser");
        testUser.setFullName("Test User");
        testUser.setEmail("test@test.com");
        testUser.setPassword("pass");
        testUser.setRole(role);
        userRepository.save(testUser);

        testTour = new Tour();
        testTour.setTitle("Tour 1");
        testTour.setStatus("ACTIVE");
        testTour.setPrice(BigDecimal.valueOf(100));
        tourRepository.save(testTour);

        Booking booking = new Booking();
        booking.setUser(testUser);
        booking.setTour(testTour);
        booking.setStatus("PENDING");
        booking.setNumberOfPeople(2);
        booking.setTotalPrice(BigDecimal.valueOf(200));
        bookingRepository.save(booking);
    }

    @Test
    void findByUser_ShouldReturnBookings_WhenUserMatches() {
        List<Booking> result = bookingRepository.findByUser(testUser);
        assertThat(result).hasSize(1);
    }

    @Test
    void findByTour_ShouldReturnBookings_WhenTourMatches() {
        List<Booking> result = bookingRepository.findByTour(testTour);
        assertThat(result).hasSize(1);
    }

    @Test
    void findByStatus_ShouldReturnBookings_WhenStatusMatches() {
        List<Booking> result = bookingRepository.findByStatus("PENDING");
        assertThat(result).hasSize(1);
    }

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    /** Don da huy khong giu cho nao nen khong phai luot dat. */
    @Test
    void tourBookedCount_ShouldIgnoreCancelledBookings() {
        Booking cancelled = new Booking();
        cancelled.setUser(testUser);
        cancelled.setTour(testTour);
        cancelled.setStatus("CANCELLED");
        cancelled.setNumberOfPeople(5);
        cancelled.setTotalPrice(BigDecimal.valueOf(500));
        bookingRepository.save(cancelled);
        entityManager.flush();
        entityManager.clear();

        Tour reloaded = tourRepository.findById(testTour.getId()).orElseThrow();
        assertThat(reloaded.getBookedCount()).isEqualTo(2);
    }

    private void paidBooking(String bookedAtUtc, int price) {
        Booking booking = new Booking();
        booking.setUser(testUser);
        booking.setTour(testTour);
        booking.setStatus("PAID");
        booking.setNumberOfPeople(1);
        booking.setTotalPrice(BigDecimal.valueOf(price));
        bookingRepository.saveAndFlush(booking);
        // @CreationTimestamp ghi de gio hien tai luc luu, nen phai sua lai sau.
        entityManager.createQuery("UPDATE Booking b SET b.bookingDate = :bookedAt WHERE b.id = :id")
                .setParameter("bookedAt", java.time.LocalDateTime.parse(bookedAtUtc))
                .setParameter("id", booking.getId())
                .executeUpdate();
    }

    /** Gio luu la UTC: 17 gio ngay cuoi thang o UTC da la ngay 1 thang sau o Viet Nam. */
    @Test
    void sumPaidRevenueByMonth_ShouldFollowTheVietnameseCalendar() {
        paidBooking("2026-12-31T16:59:59", 100);
        paidBooking("2026-12-31T17:00:00", 20);
        paidBooking("2027-01-15T03:00:00", 3);

        assertThat(bookingRepository.sumPaidRevenueByMonth())
                .extracting(row -> row.getRevenueYear() + "-" + row.getRevenueMonth() + ": " + row.getRevenue().intValue())
                .containsExactly("2026-12: 100", "2027-1: 23");
    }

    @Test
    void findByStatus_ShouldPageWithinTheStatus() {
        assertThat(bookingRepository.findByStatus("PENDING", org.springframework.data.domain.PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(1);
        assertThat(bookingRepository.findByStatus("PAID", org.springframework.data.domain.PageRequest.of(0, 10))
                .getTotalElements()).isZero();
    }
}
