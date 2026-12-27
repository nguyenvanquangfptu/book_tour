package myproject.booking_tour.service;

import lombok.RequiredArgsConstructor;
import myproject.booking_tour.dto.request.OpenDeparturesRequest;
import myproject.booking_tour.dto.request.UpdateDepartureRequest;
import myproject.booking_tour.dto.response.DepartureResponse;
import myproject.booking_tour.entity.AuditLog;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.TourSchedule;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.exception.ResourceNotFoundException;
import myproject.booking_tour.repository.AuditLogRepository;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.EntityLocker;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.TourScheduleRepository;
import myproject.booking_tour.security.SecurityUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Cac doan khoi hanh cua tour. Moi doan la mot dong tour_schedules co suc chua
 * rieng; dat cho va hoan cho chi dung toi DUNG MOT dong.
 *
 * Moi noi can biet "ngay nay dat duoc khong" - trang tour, gio hang, luc dat
 * that - deu hoi lop nay, de khong co hai cau tra loi khac nhau.
 */
@Service
@RequiredArgsConstructor
public class DepartureService {

    /**
     * Ngung nhan khach 3 ngay truoc khi khoi hanh. Con so nay di cung hai han
     * trong BookingAutoCancelService: cho duyet toi da 48 gio, roi 24 gio de
     * thanh toan. Nhan don sat hon thi doan co the da di ma don chua tra tien.
     */
    public static final int BOOKING_CUTOFF_DAYS = 3;

    /** Mo mot lan toi da mot nam. */
    private static final int MAX_RANGE_DAYS = 366;

    /**
     * Ngay khoi hanh la ngay o Viet Nam. May chu chay gio UTC, nen tu 0 gio den
     * 7 gio sang LocalDate.now() van la ngay hom truoc.
     */
    private static final ZoneId TOUR_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final TourRepository tourRepository;
    private final TourScheduleRepository tourScheduleRepository;
    private final BookingRepository bookingRepository;
    private final AuditLogRepository auditLogRepository;
    private final EntityLocker entityLocker;

    public static LocalDate today() {
        return LocalDate.now(TOUR_ZONE);
    }

    /** Ngay khoi hanh som nhat con nhan khach. */
    public static LocalDate earliestBookableDate() {
        return today().plusDays(BOOKING_CUTOFF_DAYS);
    }

    /** Tour 3 ngay di ngay 10 thi ve ngay 12. */
    public static LocalDate returnDate(LocalDate departureDate, int durationDays) {
        return departureDate.plusDays(durationDays - 1L);
    }

    // ----- Khach hang -----

    /** Cac doan khach chon duoc, gom ca doan vua het cho. */
    @Transactional(readOnly = true)
    public List<DepartureResponse> getOpenDepartures(Long tourId) {
        Tour tour = findTour(tourId);
        // Cung quy tac voi trang chi tiet tour: tour chua ban thi coi nhu khong co.
        if (!"ACTIVE".equals(tour.getStatus()) && !SecurityUtil.isAdmin()) {
            throw new ResourceNotFoundException("Tour not found with id: " + tourId);
        }
        return tourScheduleRepository.findOpenDepartures(tourId, earliestBookableDate()).stream()
                .map(departure -> toResponse(departure, tour))
                .toList();
    }

    /**
     * Vi sao khong dat duoc ngay nay cho "people" khach.
     *
     * @return cau giai thich cho khach, hoac null neu dat duoc
     */
    @Transactional(readOnly = true)
    public String problemWith(Long tourId, LocalDate date, int people) {
        if (date.isBefore(today())) {
            return "Ngày khởi hành không được nằm trong quá khứ.";
        }
        TourSchedule departure = tourScheduleRepository.findFirstByTourIdAndDepartureDate(tourId, date).orElse(null);
        if (departure == null) {
            return "Tour không có đoàn khởi hành ngày " + date.format(DATE_FORMAT)
                    + ". Vui lòng chọn một ngày trong lịch khởi hành.";
        }
        if (!TourSchedule.OPEN.equals(departure.getStatus())) {
            return closedMessage(date);
        }
        if (date.isBefore(earliestBookableDate())) {
            return "Đoàn khởi hành ngày " + date.format(DATE_FORMAT) + " đã hết hạn nhận khách, vui lòng đặt trước ít nhất "
                    + BOOKING_CUTOFF_DAYS + " ngày.";
        }
        if (departure.getAvailableSlots() < people) {
            return notEnoughSlotsMessage(date, people, departure.getAvailableSlots());
        }
        return null;
    }

    /**
     * Giu cho cho mot don. Lan kiem tra o tren chi de bao loi cho ro; quyet dinh
     * that nam trong cau UPDATE nguyen tu cua deductSlots.
     */
    @Transactional
    public TourSchedule reserve(Long tourId, LocalDate date, int people) {
        if (date == null) {
            throw new BadRequestException("Vui lòng chọn ngày khởi hành.");
        }
        String problem = problemWith(tourId, date, people);
        if (problem != null) {
            throw new BadRequestException(problem);
        }

        TourSchedule departure = tourScheduleRepository.findFirstByTourIdAndDepartureDate(tourId, date).orElseThrow();
        if (tourScheduleRepository.deductSlots(departure.getId(), people) == 0) {
            // Giua lan kiem tra va luc tru, khach khac da lay mat cho hoac admin
            // vua dong doan.
            int remaining = tourScheduleRepository.findAvailableSlots(departure.getId()).orElse(0);
            throw new BadRequestException(remaining >= people
                    ? closedMessage(date)
                    : notEnoughSlotsMessage(date, people, remaining));
        }
        return departure;
    }

    /** Tra cho ve dung doan da giu, ke ca khi doan da dong hoac tour da bi xoa. */
    @Transactional
    public void release(Long departureId, int people) {
        tourScheduleRepository.restoreSlots(departureId, people);
    }

    private static String closedMessage(LocalDate date) {
        return "Đoàn khởi hành ngày " + date.format(DATE_FORMAT) + " đã ngừng nhận khách.";
    }

    private static String notEnoughSlotsMessage(LocalDate date, int people, int remaining) {
        return "Đoàn khởi hành ngày " + date.format(DATE_FORMAT) + " không đủ chỗ cho " + people
                + " khách, chỉ còn " + remaining + " chỗ trống.";
    }

    // ----- Quan tri -----

    /** Moi doan chua khoi hanh, ke ca doan da dong. */
    @Transactional(readOnly = true)
    public List<DepartureResponse> getDepartures(Long tourId) {
        Tour tour = findTour(tourId);
        return tourScheduleRepository.findDepartures(tourId, today()).stream()
                .map(departure -> toResponse(departure, tour))
                .toList();
    }

    public record OpenResult(int created, int skipped) {}

    /** Mo doan cho moi ngay khop. Ngay da co doan thi giu nguyen, khong ghi de suc chua. */
    @Transactional
    public OpenResult openDepartures(Long tourId, OpenDeparturesRequest request) {
        Tour tour = findTour(tourId);
        LocalDate from = request.getFrom();
        LocalDate to = request.getTo();
        if (from.isBefore(today())) {
            throw new BadRequestException("Ngày bắt đầu không được nằm trong quá khứ.");
        }
        if (to.isBefore(from)) {
            throw new BadRequestException("Ngày kết thúc phải từ ngày bắt đầu trở đi.");
        }
        if (to.isAfter(from.plusDays(MAX_RANGE_DAYS))) {
            throw new BadRequestException("Mỗi lần chỉ mở được lịch trong vòng một năm.");
        }
        Integer capacity = request.getCapacity() != null ? request.getCapacity() : tour.getMaxPeople();
        if (capacity == null || capacity < 1) {
            throw new BadRequestException("Vui lòng nhập sức chứa của đoàn.");
        }

        List<LocalDate> matching = from.datesUntil(to.plusDays(1))
                .filter(date -> request.getWeekdays().contains(date.getDayOfWeek()))
                .toList();
        if (matching.isEmpty()) {
            throw new BadRequestException("Không có ngày nào trong khoảng này rơi vào các thứ đã chọn.");
        }

        Set<LocalDate> existing = new HashSet<>(tourScheduleRepository.findDepartureDatesBetween(tourId, from, to));
        List<TourSchedule> created = matching.stream()
                .filter(date -> !existing.contains(date))
                .map(date -> newDeparture(tour, date, capacity))
                .toList();
        tourScheduleRepository.saveAll(created);

        if (!created.isEmpty()) {
            audit("Tour", tourId, "OPEN_DEPARTURES", null, created.size() + " đoàn từ "
                    + created.get(0).getDepartureDate() + " đến " + created.get(created.size() - 1).getDepartureDate()
                    + ", sức chứa " + capacity);
        }
        return new OpenResult(created.size(), matching.size() - created.size());
    }

    private static TourSchedule newDeparture(Tour tour, LocalDate date, int capacity) {
        TourSchedule departure = new TourSchedule();
        departure.setTour(tour);
        departure.setDepartureDate(date);
        departure.setCapacity(capacity);
        departure.setAvailableSlots(capacity);
        departure.setStatus(TourSchedule.OPEN);
        return departure;
    }

    /** Doi suc chua, dong hoac mo lai mot doan. */
    @Transactional
    public DepartureResponse updateDeparture(Long tourId, Long departureId, UpdateDepartureRequest request) {
        Tour tour = findTour(tourId);
        // Khoa dong truoc khi doc so da ban: khong khoa thi mot don dat dung luc
        // nay bi ghi de, va doan ban qua so cho that.
        TourSchedule departure = lockDeparture(tourId, departureId);
        if (departure.getDepartureDate().isBefore(today())) {
            throw new BadRequestException("Đoàn này đã khởi hành nên không thể thay đổi.");
        }

        int sold = departure.getCapacity() - departure.getAvailableSlots();
        if (request.getCapacity() < sold) {
            throw new BadRequestException("Đoàn này đã bán " + sold + " chỗ, không thể giảm sức chứa xuống "
                    + request.getCapacity() + ".");
        }

        String before = describe(departure);
        departure.setCapacity(request.getCapacity());
        departure.setAvailableSlots(request.getCapacity() - sold);
        departure.setStatus(request.getStatus());
        tourScheduleRepository.save(departure);
        audit("TourSchedule", departureId, "UPDATE_DEPARTURE", before, describe(departure));
        return toResponse(departure, tour);
    }

    @Transactional
    public void deleteDeparture(Long tourId, Long departureId) {
        findTour(tourId);
        TourSchedule departure = lockDeparture(tourId, departureId);
        if (bookingRepository.existsByScheduleId(departureId)) {
            throw new BadRequestException("Đoàn này đã có đơn đặt nên không thể xóa. Hãy đóng đoàn để ngừng nhận khách.");
        }
        audit("TourSchedule", departureId, "DELETE_DEPARTURE", describe(departure), null);
        tourScheduleRepository.delete(departure);
    }

    private Tour findTour(Long tourId) {
        return tourRepository.findById(tourId)
                .orElseThrow(() -> new ResourceNotFoundException("Tour not found with id: " + tourId));
    }

    private TourSchedule lockDeparture(Long tourId, Long departureId) {
        return entityLocker.lockForUpdate(TourSchedule.class, departureId)
                .filter(departure -> departure.getTour().getId().equals(tourId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đoàn khởi hành này."));
    }

    private static String describe(TourSchedule departure) {
        return departure.getDepartureDate() + ", " + departure.getStatus() + ", sức chứa " + departure.getCapacity()
                + ", còn " + departure.getAvailableSlots();
    }

    private void audit(String entityName, Long entityId, String action, String oldValue, String newValue) {
        AuditLog log = new AuditLog();
        log.setEntityName(entityName);
        log.setEntityId(entityId);
        log.setAction(action);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setUserId(SecurityUtil.getCurrentUserId());
        auditLogRepository.save(log);
    }

    private static DepartureResponse toResponse(TourSchedule departure, Tour tour) {
        LocalDate date = departure.getDepartureDate();
        boolean bookable = TourSchedule.OPEN.equals(departure.getStatus())
                && departure.getAvailableSlots() > 0
                && !date.isBefore(earliestBookableDate());
        return new DepartureResponse(departure.getId(), date, returnDate(date, tour.getDurationDays()),
                departure.getCapacity(), departure.getAvailableSlots(), departure.getStatus(), bookable);
    }
}
