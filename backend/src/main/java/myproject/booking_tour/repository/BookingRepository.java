package myproject.booking_tour.repository;

import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * KHONG dat @EntityGraph nap san user/tour o day.
 *
 * Tour va User mang @SQLRestriction("is_deleted = false"), va quan he tu booking
 * la bat buoc nen Hibernate noi bang INNER JOIN. Mot tour bi dua vao thung rac
 * la moi don cua no BIEN MAT: khoi lich su cua khach da tra tien, khoi trang
 * quan tri, khoi doanh thu, va khoi ca tac vu huy don qua han - nen cho bi giu
 * mai. Nap LAZY thi dong nao cung con; hibernate.default_batch_fetch_size gom
 * cac lan nap thanh mot cau IN (...) nen khong thanh N+1.
 */
@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByUser(User user);

    List<Booking> findByTour(Tour tour);

    List<Booking> findByStatus(String status);

    Page<Booking> findByStatus(String status, Pageable pageable);

    @Query("SELECT b FROM Booking b WHERE b.user.id = :userId")
    List<Booking> findByUserId(@Param("userId") Long userId);

    /**
     * So don con can den tour nay: cho duyet, cho thanh toan, hoac da tra tien
     * ma chua khoi hanh.
     */
    @Query("""
            SELECT COUNT(b) FROM Booking b
             WHERE b.tour.id = :tourId
               AND (b.status IN ('PENDING', 'CONFIRMED')
                    OR (b.status = 'PAID' AND b.travelDate >= :today))
            """)
    long countUnfinishedByTourId(@Param("tourId") Long tourId, @Param("today") LocalDate today);

    /** Nhu tren, tinh theo chu don. */
    @Query("""
            SELECT COUNT(b) FROM Booking b
             WHERE b.user.id = :userId
               AND (b.status IN ('PENDING', 'CONFIRMED')
                    OR (b.status = 'PAID' AND b.travelDate >= :today))
            """)
    long countUnfinishedByUserId(@Param("userId") Long userId, @Param("today") LocalDate today);

    /** Doan da tung co don nao chua, ke ca don da huy (khoa ngoai van tro toi no). */
    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.schedule.id = :scheduleId")
    boolean existsByScheduleId(@Param("scheduleId") Long scheduleId);

    /** Khach da tra tien cho tour nay chua - dieu kien de duoc viet danh gia. */
    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
             WHERE b.user.id = :userId AND b.tour.id = :tourId
               AND b.status IN ('PAID', 'COMPLETED')
            """)
    boolean existsPaidByUserIdAndTourId(@Param("userId") Long userId, @Param("tourId") Long tourId);

    // --- Thong ke cho bang dieu khien. Doanh thu chi tinh don DA THANH TOAN:
    // don CONFIRMED moi duoc duyet, khach chua tra dong nao va phan lon se bi
    // huy sau 24 gio.

    @Query("SELECT COALESCE(SUM(b.totalPrice), 0) FROM Booking b WHERE b.status = 'PAID'")
    BigDecimal sumPaidRevenue();

    interface MonthlyRevenueRow {
        int getRevenueYear();
        int getRevenueMonth();
        BigDecimal getRevenue();
    }

    /**
     * bookingDate luu gio UTC, cong 7 tieng de gom theo lich Viet Nam. Khong cong
     * thi don dat tu 0 den 7 gio sang ngay 1 bi tinh vao thang truoc.
     */
    @Query("""
            SELECT YEAR(b.bookingDate + 7 hour) AS revenueYear, MONTH(b.bookingDate + 7 hour) AS revenueMonth,
                   SUM(b.totalPrice) AS revenue
              FROM Booking b
             WHERE b.status = 'PAID' AND b.bookingDate IS NOT NULL
             GROUP BY YEAR(b.bookingDate + 7 hour), MONTH(b.bookingDate + 7 hour)
             ORDER BY YEAR(b.bookingDate + 7 hour), MONTH(b.bookingDate + 7 hour)
            """)
    List<MonthlyRevenueRow> sumPaidRevenueByMonth();

    interface TopTourRow {
        Long getTourId();
        String getTourTitle();
        long getBookings();
        BigDecimal getRevenue();
    }

    @Query("""
            SELECT b.tour.id AS tourId, MAX(b.tourTitle) AS tourTitle, COUNT(b) AS bookings, SUM(b.totalPrice) AS revenue
              FROM Booking b
             WHERE b.status = 'PAID'
             GROUP BY b.tour.id
             ORDER BY SUM(b.totalPrice) DESC
            """)
    List<TopTourRow> findTopToursByPaidRevenue(Pageable pageable);
}
