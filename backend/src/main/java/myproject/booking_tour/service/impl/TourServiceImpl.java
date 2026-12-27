package myproject.booking_tour.service.impl;

import myproject.booking_tour.dto.request.TourRequest;
import myproject.booking_tour.dto.response.PageResponse;
import myproject.booking_tour.dto.response.TourResponse;
import myproject.booking_tour.dto.response.PopularDestinationResponse;
import myproject.booking_tour.entity.Accommodation;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.Utility;
import myproject.booking_tour.entity.TourSchedule;
import myproject.booking_tour.exception.ResourceNotFoundException;
import myproject.booking_tour.mapper.TourMapper;
import myproject.booking_tour.repository.AccommodationRepository;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.UtilityRepository;
import myproject.booking_tour.repository.AuditLogRepository;
import myproject.booking_tour.service.TourService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TourServiceImpl implements TourService {

    private final TourRepository tourRepository;
    private final AccommodationRepository accommodationRepository;
    private final UtilityRepository utilityRepository;
    private final AuditLogRepository auditLogRepository;
    private final myproject.booking_tour.repository.TourScheduleRepository tourScheduleRepository;
    private final myproject.booking_tour.repository.BookingRepository bookingRepository;
    private final TourMapper tourMapper;

    /**
     * Cot duoc phep sap xep. sortBy den thang tu query string, va Spring Data
     * doi chieu no voi thuoc tinh cua entity: mot ten khong ton tai lam
     * PropertyReferenceException bay ra thanh 500. Danh sach trang cho phep
     * bien moi ten la cua nguoi goi thanh mot lua chon hop le.
     */
    private static final java.util.Set<String> SORTABLE_TOUR_FIELDS = java.util.Set.of(
            "id", "title", "price", "destination", "duration", "rating", "bookedCount");
    private static final String DEFAULT_SORT_FIELD = "id";

    /**
     * Ba trang thai ma database chap nhan. Rang buoc ck_tours_status chi cho
     * phep dung ba gia tri nay hoac NULL.
     *
     * Truoc day khong cho nao doi chieu gi ca: PUT /api/tours/{id}/status nhan
     * status thang tu query string va gan vao entity, nen mot gia tri go sai -
     * "Active" thay vi "ACTIVE" chang han - di het duong xuong database roi bi
     * rang buoc CHECK chan lai, thanh 500 kem stack trace. Loi cua ben goi ma
     * tra ve nhu may chu hong.
     */
    private static final java.util.Set<String> ALLOWED_TOUR_STATUSES =
            java.util.Set.of("ACTIVE", "INACTIVE", "SOLD_OUT");

    private void assertStatusAllowed(String status) {
        if (!ALLOWED_TOUR_STATUSES.contains(status)) {
            throw new myproject.booking_tour.exception.BadRequestException(
                    "Trạng thái tour không hợp lệ. Chỉ chấp nhận: ACTIVE, INACTIVE, SOLD_OUT.");
        }
    }

    @Override
    @org.springframework.cache.annotation.Cacheable("popularDestinations")
    public List<PopularDestinationResponse> getPopularDestinations(int limit) {
        return tourRepository.findPopularDestinations(PageRequest.of(0, myproject.booking_tour.utils.PageableUtils.safeSize(limit)));
    }

    /**
     * Chi ADMIN moi duoc xem tour khong o trang thai ACTIVE (de sua/xem truoc).
     * Voi nguoi dung thuong, tour INACTIVE hoac SOLD_OUT phai coi nhu khong ton
     * tai - nem 404 chu KHONG nem 403, vi 403 se xac nhan "co tour o slug nay"
     * va lo thong tin cho nguoi do biet slug.
     *
     * Chot chan nam o service chu khong o frontend: /tours/slug/{slug} la
     * endpoint cong khai, ai cung goi truc tiep duoc.
     */
    private void assertVisible(Tour tour, String identifier) {
        if (!"ACTIVE".equals(tour.getStatus())
                && !myproject.booking_tour.security.SecurityUtil.isAdmin()) {
            throw new ResourceNotFoundException("Tour not found: " + identifier);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public TourResponse getTourById(Long id) {
        Tour tour = tourRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tour not found with id: " + id));
        assertVisible(tour, String.valueOf(id));
        return tourMapper.toResponse(tour);
    }

    @Override
    @Transactional(readOnly = true)
    public TourResponse getTourBySlug(String slug) {
        Tour tour = tourRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tour not found with slug: " + slug));
        assertVisible(tour, slug);
        return tourMapper.toResponse(tour);
    }

    private String generateUniqueSlug(String title) {
        String baseSlug = myproject.booking_tour.utils.SlugUtils.toSlug(title);
        String slug = baseSlug;
        int counter = 1;
        while (tourRepository.isSlugTaken(slug)) {
            slug = baseSlug + "-" + counter;
            counter++;
        }
        return slug;
    }


    @Override
    @Transactional(readOnly = true)
    public List<TourResponse> searchTours(String keyword) {
        return tourRepository.findByTitleContainingIgnoreCaseAndStatusNot(keyword, "DELETED").stream()
                .map(tourMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TourResponse> searchAndFilterTours(String keyword, String destination, Integer durationDays, Integer guests, BigDecimal minPrice, BigDecimal maxPrice, String status, List<String> tourTypes, List<String> transports, int page, int size, String sortBy, String sortDir) {
        if (!myproject.booking_tour.security.SecurityUtil.isAdmin()) {
            status = "ACTIVE";
        }
        // Endpoint nay CONG KHAI. Ba tham so duoi day di thang tu query string
        // vao PageRequest/Sort, nen truoc do ?size=1000000 la mot lenh nap mot
        // trieu dong khong can dang nhap, con ?page=-1 hay ?sortBy=khongtontai
        // deu thanh 500 kem stack trace.
        String safeSortBy = SORTABLE_TOUR_FIELDS.contains(sortBy) ? sortBy : DEFAULT_SORT_FIELD;
        org.springframework.data.domain.Sort sort =
                org.springframework.data.domain.Sort.Direction.DESC.name().equalsIgnoreCase(sortDir)
                        ? org.springframework.data.domain.Sort.by(safeSortBy).descending()
                        : org.springframework.data.domain.Sort.by(safeSortBy).ascending();
        org.springframework.data.domain.Pageable pageable =
                org.springframework.data.domain.PageRequest.of(
                        myproject.booking_tour.utils.PageableUtils.safePage(page),
                        myproject.booking_tour.utils.PageableUtils.safeSize(size),
                        sort);
        org.springframework.data.jpa.domain.Specification<Tour> spec = myproject.booking_tour.repository.specification.TourSpecification.filterTours(keyword, destination, durationDays, guests, minPrice, maxPrice, status, tourTypes, transports);
        org.springframework.data.domain.Page<Tour> tours = tourRepository.findAll(spec, pageable);
        List<TourResponse> content = tours.getContent().stream().map(tourMapper::toResponse).collect(Collectors.toList());
        return PageResponse.<TourResponse>builder()
                .pageNumber(tours.getNumber())
                .pageSize(tours.getSize())
                .totalElements(tours.getTotalElements())
                .totalPages(tours.getTotalPages())
                .isLast(tours.isLast())
                .content(content)
                .build();
    }

    @Override
    @Transactional
    @org.springframework.cache.annotation.CacheEvict(value = {"tourOptions", "popularDestinations"}, allEntries = true)
    public TourResponse createTour(TourRequest request) {
        Tour tour = tourMapper.toEntity(request);
        
        tour.setSlug(generateUniqueSlug(tour.getTitle()));

        // Map Accommodations from set of IDs in Request
        if (request.getAccommodationIds() != null && !request.getAccommodationIds().isEmpty()) {
            java.util.List<Accommodation> accommodations = accommodationRepository.findAllById(request.getAccommodationIds());
            if (accommodations.size() != request.getAccommodationIds().size()) {
                throw new ResourceNotFoundException("One or more Accommodations not found");
            }
            tour.setAccommodations(new java.util.HashSet<>(accommodations));
        }

        // Map Utilities from set in Request
        if (request.getUtilityIds() != null && !request.getUtilityIds().isEmpty()) {
            java.util.List<Utility> utilities = utilityRepository.findAllById(request.getUtilityIds());
            tour.setUtilities(utilities);
        }

        if (tour.getAvailableSlots() == null) {
            tour.setAvailableSlots(tour.getMaxPeople() != null ? tour.getMaxPeople() : 0);
        }

        if (tour.getStatus() == null || tour.getStatus().trim().isEmpty()) {
            tour.setStatus("INACTIVE");
        } else {
            assertStatusAllowed(tour.getStatus());
        }

        if ("ACTIVE".equals(tour.getStatus())) {
            boolean hasInactiveAcc = tour.getAccommodations().stream()
                    .anyMatch(acc -> Boolean.FALSE.equals(acc.getIsActive()));
            if (hasInactiveAcc) {
                throw new myproject.booking_tour.exception.BadRequestException(
                        "Không thể mở bán Tour: Tồn tại Nơi lưu trú đang ngưng hoạt động.");
            }
        }

        Tour savedTour = tourRepository.save(tour);
        return tourMapper.toResponse(savedTour);
    }

    @Override
    @Transactional
    @org.springframework.cache.annotation.CacheEvict(value = {"tourOptions", "popularDestinations"}, allEntries = true)
    public TourResponse updateTour(Long id, TourRequest request) {
        Tour tour = tourRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tour not found with id: " + id));

        if (!tour.getTitle().equals(request.getTitle()) || tour.getSlug() == null || tour.getSlug().isEmpty()) {
            tour.setSlug(generateUniqueSlug(request.getTitle()));
        }
        tour.setTitle(request.getTitle());
        tour.setDestination(request.getDestination());
        tour.setDescription(request.getDescription());
        
        if (tour.getPrice() != null && request.getPrice() != null && tour.getPrice().compareTo(request.getPrice()) != 0) {
            myproject.booking_tour.entity.AuditLog log = new myproject.booking_tour.entity.AuditLog();
            log.setEntityName("Tour");
            log.setEntityId(tour.getId());
            log.setAction("UPDATE_PRICE");
            log.setOldValue(tour.getPrice().toString());
            log.setNewValue(request.getPrice().toString());
            log.setUserId(myproject.booking_tour.security.SecurityUtil.getCurrentUserId());
            auditLogRepository.save(log);
        }
        
        tour.setPrice(request.getPrice());
        tour.setDuration(request.getDuration());
        tour.setImageUrl(request.getImageUrl());
        tour.setImages(request.getImages());

        tour.setMaxPeople(request.getMaxPeople());
        tour.setTourType(request.getTourType());
        tour.setTransport(request.getTransport());
        tour.setHighlights(request.getHighlights());
        
        if (request.getItinerary() != null) {
            myproject.booking_tour.entity.AuditLog log = new myproject.booking_tour.entity.AuditLog();
            log.setEntityName("Tour");
            log.setEntityId(tour.getId());
            log.setAction("UPDATE_ITINERARY");
            log.setOldValue("Old itinerary size: " + (tour.getItinerary() != null ? tour.getItinerary().size() : 0));
            log.setNewValue("New itinerary size: " + request.getItinerary().size());
            log.setUserId(myproject.booking_tour.security.SecurityUtil.getCurrentUserId());
            auditLogRepository.save(log);

            tour.getItinerary().clear();
            List<myproject.booking_tour.entity.TourItinerary> newItinerary = request.getItinerary().stream().map(dto -> {
                myproject.booking_tour.entity.TourItinerary item = new myproject.booking_tour.entity.TourItinerary();
                item.setDay(dto.getDay());
                item.setTitle(dto.getTitle());
                item.setDescription(dto.getDescription());
                return item;
            }).collect(Collectors.toList());
            tour.getItinerary().addAll(newItinerary);
        }

        // Only update availableSlots if explicitly provided, otherwise preserve existing or calculate
        if (request.getAvailableSlots() != null) {
            if (tour.getAvailableSlots() != null && !tour.getAvailableSlots().equals(request.getAvailableSlots())) {
                myproject.booking_tour.entity.AuditLog log = new myproject.booking_tour.entity.AuditLog();
                log.setEntityName("Tour");
                log.setEntityId(tour.getId());
                log.setAction("UPDATE_AVAILABLE_SLOTS");
                log.setOldValue(String.valueOf(tour.getAvailableSlots()));
                log.setNewValue(String.valueOf(request.getAvailableSlots()));
                log.setUserId(myproject.booking_tour.security.SecurityUtil.getCurrentUserId());
                auditLogRepository.save(log);
            }
            tour.setAvailableSlots(request.getAvailableSlots());
        }

        // Thieu status trong payload thi GIU NGUYEN trang thai dang co, khong
        // ghi de bang null. Mot tour mat trang thai la mot tour bien khoi moi
        // danh sach cua khach: assertVisible chi cho qua dung "ACTIVE".
        if (request.getStatus() != null) {
            assertStatusAllowed(request.getStatus());
            tour.setStatus(request.getStatus());
        }

        // Map Accommodations
        if (request.getAccommodationIds() != null && !request.getAccommodationIds().isEmpty()) {
            java.util.List<Accommodation> accommodations = accommodationRepository.findAllById(request.getAccommodationIds());
            if (accommodations.size() != request.getAccommodationIds().size()) {
                throw new ResourceNotFoundException("One or more Accommodations not found");
            }
            tour.setAccommodations(new java.util.HashSet<>(accommodations));
        } else {
            tour.getAccommodations().clear();
        }

        // Map Utilities
        if (request.getUtilityIds() != null) {
            java.util.List<Utility> utilities = utilityRepository.findAllById(request.getUtilityIds());
            tour.setUtilities(utilities);
        }

        Tour updatedTour = tour;

        if ("ACTIVE".equals(updatedTour.getStatus())) {
            boolean hasInactiveAcc = updatedTour.getAccommodations().stream()
                    .anyMatch(acc -> Boolean.FALSE.equals(acc.getIsActive()));
            if (hasInactiveAcc) {
                throw new myproject.booking_tour.exception.BadRequestException(
                        "Không thể mở bán Tour: Tồn tại Nơi lưu trú đang ngưng hoạt động. Vui lòng thay Nơi lưu trú khác trước khi Active!");
            }
        }

        updatedTour = tourRepository.save(updatedTour);
        return tourMapper.toResponse(updatedTour);
    }

    @Override
    @Transactional
    @org.springframework.cache.annotation.CacheEvict(value = {"tourOptions", "popularDestinations"}, allEntries = true)
    public void deleteTour(Long id) {
        Tour tour = tourRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tour not found with id: " + id));

        long unfinished = bookingRepository.countUnfinishedByTourId(id, java.time.LocalDate.now());
        if (unfinished > 0) {
            throw new myproject.booking_tour.exception.BadRequestException("Tour này còn " + unfinished
                    + " đơn chưa hoàn tất nên không thể xóa. Hãy chuyển tour sang \"Bản nháp\" để ngừng bán.");
        }

        myproject.booking_tour.entity.AuditLog log = new myproject.booking_tour.entity.AuditLog();
        log.setEntityName("Tour");
        log.setEntityId(tour.getId());
        log.setAction("DELETE_TOUR");
        log.setOldValue("Title: " + tour.getTitle() + ", Price: " + tour.getPrice());
        log.setUserId(myproject.booking_tour.security.SecurityUtil.getCurrentUserId());
        auditLogRepository.save(log);

        // Khong dung tourRepository.delete(tour): Hibernate xoa cac dong noi
        // truoc khi chay @SQLDelete, tour khoi phuc ve se mat noi luu tru va
        // tien ich. Xem TourRepository.softDelete.
        tourRepository.softDelete(tour.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TourResponse> getDeletedTours() {
        return tourRepository.findDeletedTours().stream()
                .map(tourMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    @org.springframework.cache.annotation.CacheEvict(value = {"tourOptions", "popularDestinations"}, allEntries = true)
    public void restoreTour(Long id) {
        tourRepository.restoreTour(id);
    }

    /**
     * So cho con trong THAT SU cho mot ngay khoi hanh: so nho nhat tren moi ngay
     * tour dien ra, dung nhu cach BookingServiceImpl tru cho luc dat.
     */
    @Override
    @Transactional(readOnly = true)
    public Integer getAvailableSlots(Long id, java.time.LocalDate date) {
        if (date == null) return 0;
        Tour tour = tourRepository.findById(id).orElse(null);
        if (tour == null) return 0;
        
        int days = myproject.booking_tour.utils.TourDurationUtils.parseDays(tour.getDuration());
        int defaultSlots = tour.getAvailableSlots() != null ? tour.getAvailableSlots() : (tour.getMaxPeople() != null ? tour.getMaxPeople() : 0);
        int minAvailable = defaultSlots;

        for (int i = 0; i < days; i++) {
            java.time.LocalDate checkDate = date.plusDays(i);
            int availableOnDate = tourScheduleRepository.findFirstByTourIdAndDepartureDate(id, checkDate)
                    .map(myproject.booking_tour.entity.TourSchedule::getAvailableSlots)
                    .orElse(defaultSlots);
            if (availableOnDate < minAvailable) {
                minAvailable = availableOnDate;
            }
        }
        
        return minAvailable;
    }

    @Override
    @org.springframework.cache.annotation.Cacheable("tourOptions")
    public myproject.booking_tour.dto.response.TourOptionsResponse getTourOptions() {
        return new myproject.booking_tour.dto.response.TourOptionsResponse(
            tourRepository.findDistinctDestinations(),
            tourRepository.findDistinctTourTypes(),
            tourRepository.findDistinctTransports()
        );
    }

    @Override
    @Transactional
    @org.springframework.cache.annotation.CacheEvict(value = {"tourOptions", "popularDestinations"}, allEntries = true)
    public TourResponse changeStatus(Long id, String status) {
        assertStatusAllowed(status);

        Tour tour = tourRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tour not found with id: " + id));

        if ("ACTIVE".equals(status)) {
            boolean hasInactiveAcc = tour.getAccommodations().stream()
                    .anyMatch(acc -> Boolean.FALSE.equals(acc.getIsActive()));
            if (hasInactiveAcc) {
                throw new myproject.booking_tour.exception.BadRequestException(
                        "Không thể mở bán Tour: Tồn tại Nơi lưu trú đang ngưng hoạt động. Vui lòng thay Nơi lưu trú khác trước khi Active!");
            }
        }

        myproject.booking_tour.entity.AuditLog log = new myproject.booking_tour.entity.AuditLog();
        log.setEntityName("Tour");
        log.setEntityId(tour.getId());
        log.setAction("CHANGE_STATUS");
        log.setOldValue(tour.getStatus());
        log.setNewValue(status);

        tour.setStatus(status);
        log.setUserId(myproject.booking_tour.security.SecurityUtil.getCurrentUserId());
        auditLogRepository.save(log);

        tour = tourRepository.save(tour);
        return tourMapper.toResponse(tour);
    }
}
