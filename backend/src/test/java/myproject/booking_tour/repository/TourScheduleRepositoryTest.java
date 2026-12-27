package myproject.booking_tour.repository;

import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.TourSchedule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class TourScheduleRepositoryTest {

    @Autowired
    private TourScheduleRepository tourScheduleRepository;

    @Autowired
    private TourRepository tourRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Tour testTour;
    private LocalDate departureDate;
    private Long departureId;

    @BeforeEach
    void setUp() {
        testTour = new Tour();
        testTour.setTitle("Scheduled Tour");
        testTour.setPrice(BigDecimal.valueOf(100));
        tourRepository.save(testTour);

        departureDate = LocalDate.now().plusDays(5);

        TourSchedule schedule = new TourSchedule();
        schedule.setTour(testTour);
        schedule.setDepartureDate(departureDate);
        schedule.setCapacity(20);
        schedule.setAvailableSlots(20);
        departureId = tourScheduleRepository.save(schedule).getId();
    }

    /**
     * Cac cau UPDATE hang loat khong cap nhat persistence context, nen phai xoa
     * cache tang 1 truoc khi doc lai - neu khong se doc trung entity cu va test
     * "xanh" ma khong chung minh duoc gi.
     */
    private int slotsOf(LocalDate date) {
        entityManager.clear();
        return tourScheduleRepository.findFirstByTourIdAndDepartureDate(testTour.getId(), date)
                .map(TourSchedule::getAvailableSlots)
                .orElseThrow();
    }

    @Test
    void findFirstByTourIdAndDepartureDate_ShouldReturnSchedule() {
        Optional<TourSchedule> result = tourScheduleRepository.findFirstByTourIdAndDepartureDate(testTour.getId(), LocalDate.now().plusDays(5));
        assertThat(result).isPresent();
    }

    @Test
    void deductSlots_ShouldDecrement_WhenEnoughSlots() {
        int updated = tourScheduleRepository.deductSlots(departureId, 4);

        assertThat(updated).isEqualTo(1);
        assertThat(slotsOf(departureDate)).isEqualTo(16);
    }

    @Test
    void deductSlots_ShouldRefuseAndLeaveSlotsUntouched_WhenNotEnough() {
        int updated = tourScheduleRepository.deductSlots(departureId, 21);

        assertThat(updated).isZero();
        assertThat(slotsOf(departureDate)).isEqualTo(20);
    }

    @Test
    void deductSlots_ShouldNeverOversell_WhenTwoBookingsRunBackToBack() {
        // Hai lan tru lien tiep, khong doc lai o giua - dung nhu hai request dong
        // thoi khi database da xep hang chung lai. Lan thu hai phai tinh tren so
        // cho CON LAI (5) chu khong phai so cho luc no bat dau (20).
        assertThat(tourScheduleRepository.deductSlots(departureId, 15)).isEqualTo(1);
        assertThat(tourScheduleRepository.deductSlots(departureId, 10)).isZero();

        assertThat(slotsOf(departureDate)).isEqualTo(5);
    }

    /** Doan bi dong dung luc khach bam dat: dieu kien nam trong chinh cau UPDATE. */
    @Test
    void deductSlots_ShouldRefuse_WhenTheDepartureIsClosed() {
        entityManager.getEntityManager()
                .createQuery("UPDATE TourSchedule ts SET ts.status = 'CLOSED' WHERE ts.id = :id")
                .setParameter("id", departureId).executeUpdate();

        assertThat(tourScheduleRepository.deductSlots(departureId, 1)).isZero();
        assertThat(slotsOf(departureDate)).isEqualTo(20);
    }

    @Test
    void restoreSlots_ShouldTouchOnlyThatDeparture() {
        TourSchedule nextDay = new TourSchedule();
        nextDay.setTour(testTour);
        nextDay.setDepartureDate(departureDate.plusDays(1));
        nextDay.setCapacity(20);
        nextDay.setAvailableSlots(12);
        tourScheduleRepository.save(nextDay);
        tourScheduleRepository.deductSlots(departureId, 6);

        assertThat(tourScheduleRepository.restoreSlots(departureId, 6)).isEqualTo(1);

        assertThat(slotsOf(departureDate)).isEqualTo(20);
        assertThat(slotsOf(departureDate.plusDays(1))).isEqualTo(12);
    }

    /** Hoan cho hai lan cho mot don phai bi database chan, khong duoc lang le ban them cho. */
    @Test
    void restoreSlots_ShouldNeverExceedTheCapacity() {
        assertThatThrownBy(() -> tourScheduleRepository.restoreSlots(departureId, 1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
