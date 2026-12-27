package myproject.booking_tour.repository;

import myproject.booking_tour.entity.Voucher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VoucherRepository extends JpaRepository<Voucher, Long> {
    Optional<Voucher> findByCode(String code);
    boolean existsByCode(String code);

    /**
     * Tra lai mot luot su dung khi don bi huy.
     *
     * Native query de lach dieu kien is_deleted = false: voucher co the da bi
     * admin xoa sau khi khach dat. Truoc day duong nay doc booking.getVoucher()
     * va nem EntityNotFoundException, nen don do khong bao gio huy duoc.
     *
     * Van tang version: createBooking doc-sua-ghi used_count qua entity va dua
     * vao cot nay de biet co nguoi vua thay doi.
     */
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query(value = """
            UPDATE vouchers SET used_count = used_count - 1, version = COALESCE(version, 0) + 1
             WHERE id = :voucherId AND used_count > 0
            """, nativeQuery = true)
    int releaseUse(@org.springframework.data.repository.query.Param("voucherId") Long voucherId);
}
