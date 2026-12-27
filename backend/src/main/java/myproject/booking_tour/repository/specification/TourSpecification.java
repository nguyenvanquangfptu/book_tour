package myproject.booking_tour.repository.specification;

import myproject.booking_tour.entity.TourSchedule;
import myproject.booking_tour.service.DepartureService;
import java.time.LocalDate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import myproject.booking_tour.entity.Tour;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class TourSpecification {

    public static Specification<Tour> filterTours(String keyword, String destination, LocalDate departFrom, LocalDate returnBy, Integer guests, BigDecimal minPrice, BigDecimal maxPrice, String status, List<String> tourTypes, List<String> transports) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (keyword != null && !keyword.trim().isEmpty()) {
                predicates.add(criteriaBuilder.isTrue(
                    criteriaBuilder.function("fts_match", Boolean.class, 
                        root.get("searchVector"), 
                        criteriaBuilder.literal(keyword.trim())
                    )
                ));
            }

            // Loc theo DIEM DEN, doi chieu voi chinh cot destination.
            //
            // Truoc day nhanh nay goi fts_match tren search_vector - y het nhanh
            // "keyword" ngay tren, giong nhau tung ky tu. Ma search_vector gop
            // title + destination + description, nen "loc theo diem den" thuc
            // chat la tim kiem toan van: destination=hang dong tra ve Ninh Binh
            // va Quang Binh (khop o mo ta), destination=bien tra ve 7 tour
            // (khop o tieu de), trong khi khong tour nao co diem den nhu vay.
            //
            // Dung LIKE chu khong phai bang tuyet doi vi o nhap diem den la
            // combobox go tu do co goi y, khong ep chon: nguoi dung go "Da" roi
            // gui luon van phai ra Da Nang va Da Lat.
            //
            // unaccent o CA HAI VE de go khong dau van tim duoc "Da Nang". Khu
            // dau ben Java khong dung duoc o day: Normalizer khong tach duoc
            // chu D gach ngang, con unaccent cua Postgres thi doi D -> D, hai
            // ben se khong bao gio khop nhau.
            if (destination != null && !destination.trim().isEmpty()) {
                Expression<String> normalizedColumn = criteriaBuilder.lower(
                        criteriaBuilder.function("unaccent", String.class, root.get("destination")));
                Expression<String> normalizedPattern = criteriaBuilder.lower(
                        criteriaBuilder.function("unaccent", String.class,
                                criteriaBuilder.literal("%" + destination.trim() + "%")));
                predicates.add(criteriaBuilder.like(normalizedColumn, normalizedPattern));
            }



            // Khach chon ngay hoac so nguoi: chi giu tour co MOT doan thoa ca ba
            // dieu kien cung luc - di va ve trong khoang khach ranh, va con du cho.
            if (departFrom != null || returnBy != null || guests != null) {
                Subquery<Long> departures = query.subquery(Long.class);
                Root<TourSchedule> departure = departures.from(TourSchedule.class);
                LocalDate earliest = DepartureService.earliestBookableDate();

                List<Predicate> matches = new ArrayList<>();
                matches.add(criteriaBuilder.equal(departure.get("tour").get("id"), root.get("id")));
                matches.add(criteriaBuilder.equal(departure.get("status"), TourSchedule.OPEN));
                matches.add(criteriaBuilder.greaterThanOrEqualTo(departure.<LocalDate>get("departureDate"),
                        departFrom != null && departFrom.isAfter(earliest) ? departFrom : earliest));
                matches.add(criteriaBuilder.greaterThanOrEqualTo(departure.<Integer>get("availableSlots"),
                        guests != null ? guests : 1));
                if (returnBy != null) {
                    // Ngay ve = ngay di + so ngay - 1, nen "ve khong muon hon
                    // returnBy" la "ngay di + so ngay" truoc hoac dung hom sau do.
                    Expression<LocalDate> dayAfterReturn = criteriaBuilder.function("add_days", LocalDate.class,
                            departure.get("departureDate"), root.get("durationDays"));
                    matches.add(criteriaBuilder.lessThanOrEqualTo(dayAfterReturn, returnBy.plusDays(1)));
                }
                departures.select(departure.<Long>get("id")).where(matches.toArray(new Predicate[0]));
                predicates.add(criteriaBuilder.exists(departures));
            }

            if (minPrice != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("price"), minPrice));
            }

            if (maxPrice != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("price"), maxPrice));
            }

            if (status != null && !status.trim().isEmpty()) {
                if (status.contains(",")) {
                    List<String> statusList = java.util.Arrays.asList(status.split(","));
                    predicates.add(root.get("status").in(statusList));
                } else {
                    predicates.add(criteriaBuilder.equal(root.get("status"), status));
                }
            } else {
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.notEqual(root.get("status"), "DELETED"),
                        criteriaBuilder.isNull(root.get("status"))
                ));
            }

            if (tourTypes != null && !tourTypes.isEmpty()) {
                predicates.add(root.get("tourType").in(tourTypes));
            }

            if (transports != null && !transports.isEmpty()) {
                predicates.add(root.get("transport").in(transports));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
