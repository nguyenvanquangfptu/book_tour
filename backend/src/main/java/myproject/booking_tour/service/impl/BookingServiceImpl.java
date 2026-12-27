package myproject.booking_tour.service.impl;

import myproject.booking_tour.dto.request.BookingRequest;
import myproject.booking_tour.dto.response.BookingResponse;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.exception.ResourceNotFoundException;
import myproject.booking_tour.mapper.BookingMapper;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.EntityLocker;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.UserRepository;
import myproject.booking_tour.repository.VoucherRepository;
import myproject.booking_tour.entity.TourSchedule;
import myproject.booking_tour.service.BookingAutoCancelService;
import myproject.booking_tour.service.BookingService;
import myproject.booking_tour.service.DepartureService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import myproject.booking_tour.service.EmailService;
import myproject.booking_tour.utils.ProxyIds;
import java.util.HashMap;
import java.util.Map;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookingServiceImpl implements BookingService {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final TourRepository tourRepository;
    private final VoucherRepository voucherRepository;
    private final DepartureService departureService;
    private final BookingMapper bookingMapper;
    private final EmailService emailService;
    private final EntityLocker entityLocker;

    @Value("${app.admin.email}")
    private String adminEmail;

    @Value("${frontend.url}")
    private String frontendUrl;

    @Override
    @Transactional
    public BookingResponse createBooking(BookingRequest request, Long userId) {
        // 1. tìm user
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        // 2. tìm tour
        Tour tour = tourRepository.findById(request.getTourId())
                .orElseThrow(() -> new ResourceNotFoundException("Tour not found with id: " + request.getTourId()));

        if ("SOLD_OUT".equals(tour.getStatus())) {
            throw new myproject.booking_tour.exception.BadRequestException("Rất tiếc, tour này đã hết chỗ!");
        }
        if ("INACTIVE".equals(tour.getStatus())) {
            throw new myproject.booking_tour.exception.BadRequestException("Tour này hiện đang tạm ngưng nhận khách.");
        }
        if ("DELETED".equals(tour.getStatus())) {
            throw new myproject.booking_tour.exception.BadRequestException("Tour này không còn tồn tại.");
        }

        // 3. Giữ chỗ trong đoàn khởi hành ngày đó
        TourSchedule departureSchedule = departureService.reserve(
                tour.getId(), request.getTravelDate(), request.getNumberOfPeople());

        // 4. Tạo Booking
        Booking booking = new Booking();
        booking.setUser(user);
        
        BigDecimal totalPrice = tour.getPrice().multiply(BigDecimal.valueOf(request.getNumberOfPeople()));
        
        // 4. Áp dụng Voucher (nếu có) và tính giá cuối cùng
        BigDecimal finalPrice = applyVoucherAndCalculatePrice(request, booking, totalPrice);

        // 5. Gán thông tin Booking
        booking.setTour(tour);
        booking.setTourTitle(tour.getTitle());
        booking.setDurationDays(tour.getDurationDays());
        booking.setNumberOfPeople(request.getNumberOfPeople());
        booking.setTotalPrice(finalPrice);
        booking.setStatus("PENDING");
        booking.setBookingDate(LocalDateTime.now());
        booking.setTravelDate(request.getTravelDate());
        // Khoa ngoai that toi lich khoi hanh (truoc day chi lien ket ngam qua
        // cap tour_id + travel_date, database khong the bao ve)
        booking.setSchedule(departureSchedule);
        
        booking.setCustomerName(request.getCustomerName() != null ? request.getCustomerName() : user.getFullName());
        booking.setCustomerEmail(request.getCustomerEmail() != null ? request.getCustomerEmail() : user.getEmail());
        booking.setCustomerPhone(request.getCustomerPhone());
        booking.setNote(request.getNote());

        // 6. Lưu Booking
        Booking savedBooking = bookingRepository.save(booking);

        // 7. Gửi email xác nhận
        sendBookingEmails(savedBooking, tour);

        return bookingMapper.toResponse(savedBooking);
    }

    private BigDecimal applyVoucherAndCalculatePrice(BookingRequest request, Booking booking, BigDecimal totalPrice) {
        if (request.getVoucherCode() == null || request.getVoucherCode().isBlank()) {
            return toWholeAmount(totalPrice);
        }

        // Tra theo MA chu khong theo id. Id la so tuan tu nen doan duoc: truoc
        // day ai cung dung duoc moi voucher dang hoat dong, ke ca ma chi phat
        // rieng cho mot nhom khach, ma khong can biet ma.
        myproject.booking_tour.entity.Voucher voucher = voucherRepository.findByCode(request.getVoucherCode().trim())
                .orElseThrow(() -> new BadRequestException("Voucher không tồn tại"));
        
        if (voucher.getIsActive() == null || !voucher.getIsActive()) {
            throw new BadRequestException("Voucher đã bị vô hiệu hóa");
        }
        // Han voucher la gio Viet Nam do admin nhap, con may chu chay gio UTC.
        LocalDateTime vietnamNow = LocalDateTime.now(VIETNAM);
        if (voucher.getValidUntil() != null && vietnamNow.isAfter(voucher.getValidUntil())) {
            throw new BadRequestException("Voucher đã hết hạn sử dụng");
        }
        if (voucher.getValidFrom() != null && vietnamNow.isBefore(voucher.getValidFrom())) {
            throw new BadRequestException("Voucher chưa đến thời gian sử dụng");
        }
        if (voucher.getUsageLimit() != null && voucher.getUsedCount() >= voucher.getUsageLimit()) {
            throw new BadRequestException("Voucher đã hết lượt sử dụng");
        }
        if (voucher.getMinOrderValue() != null && totalPrice.compareTo(voucher.getMinOrderValue()) < 0) {
            throw new BadRequestException("Đơn hàng chưa đạt giá trị tối thiểu để áp dụng voucher");
        }

        BigDecimal discountAmount = BigDecimal.ZERO;
        if (voucher.getDiscountAmount() != null && voucher.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            discountAmount = voucher.getDiscountAmount();
        } else if (voucher.getDiscountPercentage() != null && voucher.getDiscountPercentage() > 0) {
            // Lam tron tien giam ve so nguyen, giong het trang thanh toan
            // (Checkout.tsx) - hai ben lech nhau thi khach thay mot gia, bi tinh
            // mot gia khac.
            discountAmount = totalPrice.multiply(BigDecimal.valueOf(voucher.getDiscountPercentage()))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
            // maxDiscount = 0 nghia la KHONG chan tran, khong phai "giam toi da
            // 0 dong". O nhap nay trong form admin mac dinh la 0 va so 0 van
            // thoa required cua HTML, nen phan lon voucher phan tram duoc tao ra
            // deu mang gia tri nay - dieu kien cu kep muc giam ve 0 va khach
            // khong duoc giam dong nao, trong khi trang thanh toan van hien so
            // tien giam day du (JavaScript coi 0 la falsy nen bo qua tran).
            // Khach nhin thay mot gia, bi tinh mot gia khac, va luot voucher van
            // bi tru.
            if (voucher.getMaxDiscount() != null
                    && voucher.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0
                    && discountAmount.compareTo(voucher.getMaxDiscount()) > 0) {
                discountAmount = voucher.getMaxDiscount();
            }
        }

        BigDecimal finalPrice = toWholeAmount(totalPrice.subtract(discountAmount));
        if (finalPrice.compareTo(BigDecimal.ZERO) < 0) {
            finalPrice = BigDecimal.ZERO;
        }

        voucher.setUsedCount(voucher.getUsedCount() + 1);
        voucherRepository.save(voucher);
        booking.setVoucher(voucher);

        return finalPrice;
    }

    /** PayOS chi thu duoc so nguyen, nen gia cua don cung phai la so nguyen. */
    private static BigDecimal toWholeAmount(BigDecimal amount) {
        return amount.setScale(0, RoundingMode.HALF_UP);
    }

    /** 2600.00 -> "2.600", giong cach trang web hien gia. */
    private static String formatPrice(BigDecimal price) {
        return NumberFormat.getIntegerInstance(Locale.of("vi", "VN")).format(toWholeAmount(price));
    }

    /** May chu chay gio UTC; khach doc han thanh toan theo gio Viet Nam. */
    private static String formatVietnamTime(LocalDateTime time) {
        return time.atZone(ZoneId.systemDefault())
                .withZoneSameInstant(VIETNAM)
                .format(DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy"));
    }

    /**
     * Trang nay bat dang nhap roi moi tao link PayOS. Khong dua thang link PayOS
     * vao email: link do bi huy ngay khi khach bam thanh toan tren web, va goi
     * PayOS luc duyet thi PayOS loi la khong duyet duoc don.
     *
     * FRONTEND_URL nhan nhieu dia chi cach nhau dau phay (cho CORS), email dung
     * dia chi dau tien.
     */
    private String paymentPageUrl(Long bookingId) {
        String primary = Arrays.stream(frontendUrl.split(","))
                .map(String::trim)
                .filter(url -> !url.isEmpty())
                .findFirst()
                .orElseThrow();
        return primary.replaceAll("/+$", "") + "/payment/pay/" + bookingId;
    }

    private void sendBookingEmails(Booking savedBooking, Tour tour) {
        try {
            Map<String, Object> templateModel = new HashMap<>();
            templateModel.put("customerName", savedBooking.getCustomerName());
            templateModel.put("customerEmail", savedBooking.getCustomerEmail());
            templateModel.put("bookingId", "#" + savedBooking.getId());
            templateModel.put("tourName", tour.getTitle());
            templateModel.put("numberOfPeople", savedBooking.getNumberOfPeople());
            templateModel.put("totalPrice", formatPrice(savedBooking.getTotalPrice()));
            
            // Send to customer
            emailService.sendMessageUsingThymeleafTemplate(savedBooking.getCustomerEmail(), "Xác nhận đặt tour thành công - #" + savedBooking.getId(), "booking-confirmation", templateModel);
            
            // Notify Admin
            emailService.sendMessageUsingThymeleafTemplate(adminEmail, "Có đơn đặt tour mới - #" + savedBooking.getId(), "admin-booking-notification", templateModel);
        } catch (Exception e) {
            log.error("Khong gui duoc email dat tour cho don #{}: {}", savedBooking.getId(), e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(Long userId) {
        return bookingRepository.findByUserId(userId).stream()
                .map(bookingMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public myproject.booking_tour.dto.response.PageResponse<BookingResponse> getAllBookings(int page, int size, String status) {
        // page/size den thang tu query string: khong kep thi ?size=1000000 co nap
        // ca bang bookings, con so am lam PageRequest.of nem IllegalArgumentException
        // roi thanh 500.
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(
                myproject.booking_tour.utils.PageableUtils.safePage(page),
                myproject.booking_tour.utils.PageableUtils.safeSize(size),
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "bookingDate"));

        // Loc trang thai phai nam o day, TRUOC khi cat trang. Trang quan tri
        // truoc day loc tren 15 dong da tai ve: chon "Da thanh toan" chi con
        // nhung don PAID lot vao trang hien tai, cac trang khac bao "Chua co
        // don hang nao" du co ca tram don PAID, va so trang van dem theo tong.
        org.springframework.data.domain.Page<Booking> bookingPage = status == null || status.isBlank()
                ? bookingRepository.findAll(pageable)
                : bookingRepository.findByStatus(status.trim(), pageable);
        List<BookingResponse> responses = bookingPage.getContent().stream()
                .map(bookingMapper::toResponse)
                .collect(Collectors.toList());

        myproject.booking_tour.dto.response.PageResponse<BookingResponse> pageResponse = new myproject.booking_tour.dto.response.PageResponse<>();
        pageResponse.setContent(responses);
        pageResponse.setPageNumber(bookingPage.getNumber());
        pageResponse.setPageSize(bookingPage.getSize());
        pageResponse.setTotalElements(bookingPage.getTotalElements());
        pageResponse.setTotalPages(bookingPage.getTotalPages());
        pageResponse.setLast(bookingPage.isLast());
        return pageResponse;
    }

    @Override
    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long id) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));
        return bookingMapper.toResponse(booking);
    }

    @Override
    @Transactional
    public BookingResponse confirmBooking(Long id) {
        // 1. tìm booking
        Booking booking = entityLocker.lockForUpdate(Booking.class, id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        if ("CANCELLED".equals(booking.getStatus())) {
            throw new BadRequestException("Cannot confirm a cancelled booking!");
        }

        if ("CONFIRMED".equals(booking.getStatus())) {
            return bookingMapper.toResponse(booking); // already confirmed
        }

        // Chi don CHO DUYET moi duoc duyet. Truoc day moi trang thai khac
        // CANCELLED/CONFIRMED deu roi xuong duoi va bi ghi de thanh CONFIRMED -
        // ke ca PAID. Goi confirm tren mot don da tra tien (bam lai, goi API
        // truc tiep) ha no ve "cho thanh toan", gui cho khach email "vui long
        // thanh toan" lan nua, hien lai nut "Thanh toan ngay" de ho tra lan hai,
        // va 24 gio sau BookingScheduler huy luon don da tra tien do.
        if (!"PENDING".equals(booking.getStatus())) {
            throw new BadRequestException("Chỉ duyệt được đơn đang chờ duyệt, đơn này đang ở trạng thái "
                    + booking.getStatus() + ".");
        }

        // 2. status = CONFIRMED
        //
        // Don 0 dong (voucher giam het) thi khong con gi de tra: cong thanh toan
        // khong nhan so tien 0, nen truoc day don do duoc duyet roi bi huy tu
        // dong sau 24 gio du khach khong lam gi sai. Duyet xong la xong.
        boolean nothingToPay = booking.getTotalPrice().signum() == 0;
        booking.setStatus(nothingToPay ? "PAID" : "CONFIRMED");
        booking.setApprovedAt(LocalDateTime.now());

        // 4. save
        Booking updated = bookingRepository.save(booking);

        // 5. Send Payment Reminder Email
        try {
            Map<String, Object> templateModel = new HashMap<>();
            templateModel.put("customerName", updated.getCustomerName() != null ? updated.getCustomerName() : updated.getUser().getFullName());
            templateModel.put("bookingId", "#" + updated.getId());
            templateModel.put("tourName", updated.getTourTitle());
            templateModel.put("totalPrice", formatPrice(updated.getTotalPrice()));
            templateModel.put("numberOfPeople", updated.getNumberOfPeople());

            String emailTo = updated.getCustomerEmail() != null ? updated.getCustomerEmail() : updated.getUser().getEmail();
            if (nothingToPay) {
                emailService.sendMessageUsingThymeleafTemplate(emailTo, "Thông báo: Đơn đặt tour đã được duyệt", "booking-confirmation", templateModel);
            } else {
                templateModel.put("paymentUrl", paymentPageUrl(updated.getId()));
                templateModel.put("paymentDeadline", formatVietnamTime(BookingAutoCancelService.paymentDeadlineOf(updated)));
                emailService.sendMessageUsingThymeleafTemplate(emailTo, "Thông báo: Đơn đặt tour đã được duyệt - Vui lòng thanh toán", "payment-reminder", templateModel);
            }
        } catch (Exception e) {
            log.error("Khong gui duoc email duyet don #{}: {}", updated.getId(), e.getMessage());
        }

        return bookingMapper.toResponse(updated);
    }

    @Override
    @Transactional
    public BookingResponse cancelBooking(Long id, Long userId) {
        // Khoa truoc khi doc trang thai: hai lan bam huy cung luc truoc day cung
        // qua duoc chot "da huy" ben duoi va cung hoan cho.
        Booking booking = entityLocker.lockForUpdate(Booking.class, id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean isAdmin = "ADMIN".equals(user.getRole().getName());

        if (!booking.getUser().getId().equals(userId) && !isAdmin) {
            throw new BadRequestException("Bạn không có quyền hủy đơn đặt tour này!");
        }

        if ("CANCELLED".equals(booking.getStatus())) {
            throw new BadRequestException("Đơn đặt tour này đã được hủy trước đó!");
        }

        // Don da thanh toan: huy suong se hoan lai cho va luot voucher trong khi
        // tien van nam o PayOS, ban ghi payment van la SUCCESS, va khong co dau
        // vet hoan tien nao. Viec hoan tien phai do nguoi that quyet dinh, nen
        // chi admin moi huy duoc.
        if (!isAdmin && "PAID".equals(booking.getStatus())) {
            throw new BadRequestException(
                    "Đơn đã thanh toán không thể tự hủy. Vui lòng liên hệ bộ phận hỗ trợ để được hoàn tiền.");
        }

        // Huy sau khi tour da khoi hanh: so cho hoan lai la cho cua mot ngay da
        // qua nen vo nghia, nhung luot VOUCHER thi hoan that - khach di tour
        // xong van lay lai duoc voucher da dung.
        if (!isAdmin && booking.getTravelDate() != null
                && booking.getTravelDate().isBefore(java.time.LocalDate.now())) {
            throw new BadRequestException("Không thể hủy đơn của tour đã khởi hành.");
        }

        releaseBookingResources(booking);
        booking.setStatus("CANCELLED");

        Booking updated = bookingRepository.save(booking);
        return bookingMapper.toResponse(updated);
    }

    @Override
    @Transactional
    public boolean cancelBookingBySystem(Long id, String reason) {
        Booking booking = entityLocker.lockForUpdate(Booking.class, id).orElse(null);
        if (booking == null || "CANCELLED".equals(booking.getStatus())) {
            return false;
        }

        if ("PAID".equals(booking.getStatus())) {
            log.warn("[HuyHeThong] Bỏ qua đơn #{} ({}): đơn đã thanh toán, việc hoàn tiền phải do người thật quyết định.",
                    id, reason);
            return false;
        }

        releaseBookingResources(booking);
        booking.setStatus("CANCELLED");
        bookingRepository.save(booking);

        log.info("[HuyHeThong] Đã hủy đơn #{}: {}", id, reason);
        return true;
    }

    /**
     * Tra lai nhung gi booking dang giu: so cho trong doan khoi hanh, va luot su
     * dung voucher.
     */
    private void releaseBookingResources(Booking booking) {
        // Chi lay id tu doan va voucher, khong doc truong nao khac: voucher co the
        // da bi xoa mem, luc do nap proxy se nem EntityNotFoundException va don
        // khong huy duoc nua.
        if (booking.getSchedule() != null) {
            departureService.release(ProxyIds.idOf(booking.getSchedule(), TourSchedule::getId), booking.getNumberOfPeople());
        }

        if (booking.getVoucher() != null) {
            voucherRepository.releaseUse(ProxyIds.idOf(booking.getVoucher(), myproject.booking_tour.entity.Voucher::getId));
        }
    }

    // Viec tu dong huy don qua han da chuyen sang BookingScheduler +
    // BookingAutoCancelService. O day no vua la @Scheduled nam trong mot
    // @Service (kho tim), vua goi cancelBooking cua CHINH MINH nen ca luot quet
    // dung chung mot transaction: mot don hong keo sap ca luot.
}
