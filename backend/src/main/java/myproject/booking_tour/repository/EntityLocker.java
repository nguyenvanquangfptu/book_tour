package myproject.booking_tour.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Khoa mot dong (SELECT ... FOR UPDATE) va doc lai trang thai MOI NHAT cua no.
 *
 * Moi duong doi trang thai don dat tour - khach huy, admin duyet, webhook PayOS,
 * tac vu huy don qua han - deu phai di qua day truoc khi kiem tra trang thai.
 * Truoc day chung chi doc roi ghi: hai lan bam "Huy" cung luc cung doc duoc
 * CONFIRMED va cung hoan cho, tour 20 cho thanh 22 cho; khach huy dung luc tien
 * vao thi don mang trang thai cua ben ghi sau cung, khong ai duoc canh bao.
 *
 * VI SAO KHONG DUNG @Lock TREN MOT CAU @Query: Spring giu mot persistence
 * context suot ca request (open-in-view). Neu don da duoc nap truoc do trong
 * cung request, cau truy van co khoa van tra ve ban CU trong bo nho - khoa
 * dung, nhung quyet dinh tren du lieu sai. refresh() doc lai that su.
 *
 * Thu tu khoa: LUON khoa booking truoc, payment sau. Dao lai la deadlock.
 *
 * Goi truoc khi sua entity: refresh() bo di moi thay doi chua ghi cua no.
 */
@Component
public class EntityLocker {

    @PersistenceContext
    private EntityManager entityManager;

    public <T> Optional<T> lockForUpdate(Class<T> type, Long id) {
        T entity = id == null ? null : entityManager.find(type, id);
        if (entity == null) {
            return Optional.empty();
        }
        entityManager.refresh(entity, LockModeType.PESSIMISTIC_WRITE);
        return Optional.of(entity);
    }
}
