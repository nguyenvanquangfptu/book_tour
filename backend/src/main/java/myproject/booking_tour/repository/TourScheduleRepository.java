package myproject.booking_tour.repository;

import myproject.booking_tour.entity.TourSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TourScheduleRepository extends JpaRepository<TourSchedule, Long> {

    Optional<TourSchedule> findFirstByTourIdAndDepartureDate(Long tourId, LocalDate departureDate);

    /** Cac doan khach dat duoc, ke ca doan vua het cho (de khach thay la da het). */
    @Query("""
            SELECT ts FROM TourSchedule ts
             WHERE ts.tour.id = :tourId AND ts.status = 'OPEN' AND ts.departureDate >= :from
             ORDER BY ts.departureDate
            """)
    List<TourSchedule> findOpenDepartures(@Param("tourId") Long tourId, @Param("from") LocalDate from);

    /** Moi doan tu ngay "from", cho trang quan tri. */
    @Query("SELECT ts FROM TourSchedule ts WHERE ts.tour.id = :tourId AND ts.departureDate >= :from ORDER BY ts.departureDate")
    List<TourSchedule> findDepartures(@Param("tourId") Long tourId, @Param("from") LocalDate from);

    @Query("SELECT ts.departureDate FROM TourSchedule ts WHERE ts.tour.id = :tourId AND ts.departureDate BETWEEN :from AND :to")
    List<LocalDate> findDepartureDatesBetween(@Param("tourId") Long tourId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    interface NextDeparture {
        Long getTourId();
        LocalDate getDepartureDate();
    }

    /** Ngay khoi hanh gan nhat con cho cua tung tour - hien tren the tour. */
    @Query("""
            SELECT ts.tour.id AS tourId, MIN(ts.departureDate) AS departureDate
              FROM TourSchedule ts
             WHERE ts.tour.id IN :tourIds AND ts.status = 'OPEN'
               AND ts.availableSlots > 0 AND ts.departureDate >= :from
             GROUP BY ts.tour.id
            """)
    List<NextDeparture> findNextDepartures(@Param("tourIds") Collection<Long> tourIds, @Param("from") LocalDate from);

    /** Doc thang tu database, khong qua entity dang nam trong bo nho. */
    @Query("SELECT ts.availableSlots FROM TourSchedule ts WHERE ts.id = :id")
    Optional<Integer> findAvailableSlots(@Param("id") Long id);

    /**
     * Giu cho trong mot doan bang MOT cau lenh nguyen tu.
     *
     * Dieu kien "con mo va con du cho" nam trong chinh cau UPDATE, nen viec kiem
     * tra va viec tru khong phai hai buoc tach roi de chen vao giua. Hai request
     * dong thoi khong bao gio ghi de len nhau: database khoa dong, ap dung lan
     * luot, va moi lan deu tinh tren so cho THUC TE tai thoi diem do.
     *
     * @return 1 neu da giu duoc cho, 0 neu khong du cho hoac doan vua bi dong
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE TourSchedule ts SET ts.availableSlots = ts.availableSlots - :people
             WHERE ts.id = :id AND ts.status = 'OPEN' AND ts.availableSlots >= :people
            """)
    int deductSlots(@Param("id") Long id, @Param("people") int people);

    /**
     * Hoan cho cho dung doan da giu. Cung co che voi deductSlots: doc-sua-ghi o
     * day se ghi de ket qua cua mot lan dat chay song song.
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE TourSchedule ts SET ts.availableSlots = ts.availableSlots + :people WHERE ts.id = :id")
    int restoreSlots(@Param("id") Long id, @Param("people") int people);
}
