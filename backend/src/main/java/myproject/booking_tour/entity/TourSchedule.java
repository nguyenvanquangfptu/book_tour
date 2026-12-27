package myproject.booking_tour.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDate;

/**
 * Mot DOAN khoi hanh vao mot ngay. Moi doan co suc chua rieng: doan 10/1 kin
 * khach khong anh huong gi toi doan 11/1, du hai chuyen co ngay trung nhau.
 */
@Entity
@org.hibernate.annotations.Check(constraints = "available_slots >= 0 AND available_slots <= capacity")
@Table(
    name = "tour_schedules",
    // Rang buoc nay da co trong production tu migration V3, nhung schema cua
    // test do Hibernate tu sinh tu entity (xem src/test/resources) - khong khai
    // bao o day thi test chay tren mot schema LONG HON production, va cuoc dua
    // "hai request cung tao dong lich cho mot ngay" se khong bao gio tai hien
    // duoc trong test. Ten dat trung ten trong V3.
    uniqueConstraints = @UniqueConstraint(
        name = "uq_tour_schedules_tour_date",
        columnNames = {"tour_id", "departure_date"}
    )
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TourSchedule {

    public static final String OPEN = "OPEN";
    /** Ngung nhan khach moi. Don da co cua doan van giu nguyen. */
    public static final String CLOSED = "CLOSED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tour_id", nullable = false)
    private Tour tour;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    /** So khach toi da cua doan nay. */
    @Column(nullable = false)
    private Integer capacity;

    /** So cho con trong. So da ban = capacity - availableSlots. */
    @Column(name = "available_slots", nullable = false)
    private Integer availableSlots;

    @Column(nullable = false, length = 20)
    private String status = OPEN;

    /**
     * LUU Y: khoa lac quan KHONG phai thu bao ve so cho. Dat va huy di qua cac cau
     * UPDATE nguyen tu trong TourScheduleRepository; admin sua doan thi khoa dong
     * bang EntityLocker. Doan code moi nao muon doi availableSlots phai dung mot
     * trong hai cach do, khong doc - sua - ghi.
     */
    @Version
    @Column(name = "version")
    private Integer version;
}
