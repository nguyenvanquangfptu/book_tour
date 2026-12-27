package myproject.booking_tour.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class
Booking {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ref: bookings.user_id > users.id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Ref: bookings.tour_id > tours.id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @CreationTimestamp
    @Column(name = "booking_date")
    private LocalDateTime bookingDate;

    @Column(name = "travel_date")
    private LocalDate travelDate;

    /**
     * Ten tour va so ngay TAI LUC DAT (migration V17). Doc hai truong nay thay
     * vi booking.getTour(): tour co the da bi sua so ngay, hoac da bi xoa mem -
     * luc do proxy khong nap duoc.
     */
    @Column(name = "tour_title", length = 200)
    private String tourTitle;

    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "number_of_people", nullable = false)
    private Integer numberOfPeople;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Column(length = 50)
    private String status;

    @Column(name = "customer_name", length = 100)
    private String customerName;

    @Column(name = "customer_email", length = 100)
    private String customerEmail;

    @Column(name = "customer_phone", length = 20)
    private String customerPhone;

    @Column(name = "note", columnDefinition = "text")
    private String note;

    /**
     * Doan khoi hanh ma don nay giu cho. Huy don thi tra cho ve dung doan nay,
     * khong tinh lai tu ngay di hay so ngay cua tour.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id")
    private TourSchedule schedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voucher_id")
    private Voucher voucher;
}
