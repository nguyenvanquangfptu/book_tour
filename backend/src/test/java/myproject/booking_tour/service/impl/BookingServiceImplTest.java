package myproject.booking_tour.service.impl;

import myproject.booking_tour.dto.request.BookingRequest;
import myproject.booking_tour.dto.response.BookingResponse;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.TourSchedule;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.mapper.BookingMapper;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.EntityLocker;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.UserRepository;
import myproject.booking_tour.repository.VoucherRepository;
import myproject.booking_tour.service.DepartureService;
import myproject.booking_tour.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private TourRepository tourRepository;
    @Mock
    private VoucherRepository voucherRepository;
    @Mock
    private DepartureService departureService;
    @Mock
    private BookingMapper bookingMapper;
    @Mock
    private EmailService emailService;
    @Mock
    private EntityLocker entityLocker;

    @InjectMocks
    private BookingServiceImpl bookingService;

    private User mockUser;
    private Tour mockTour;

    @BeforeEach
    void setUp() {
        myproject.booking_tour.entity.Role customerRole = new myproject.booking_tour.entity.Role();
        customerRole.setName("CUSTOMER");

        mockUser = new User();
        mockUser.setId(1L);
        mockUser.setUsername("testuser");
        mockUser.setRole(customerRole);

        mockTour = new Tour();
        mockTour.setId(10L);
        mockTour.setStatus("ACTIVE");
        mockTour.setPrice(BigDecimal.valueOf(100));

        org.springframework.test.util.ReflectionTestUtils.setField(bookingService, "frontendUrl",
                " , https://example.com/ , http://localhost:5173");
    }

    /**
     * Duyet lai mot don da tra tien tung ha no ve CONFIRMED: khach nhan email
     * "vui long thanh toan" lan nua, thay lai nut thanh toan, va BookingScheduler
     * huy don sau 24 gio.
     */
    @Test
    void confirmBooking_ShouldRefuse_WhenBookingIsAlreadyPaid() {
        Booking booking = new Booking();
        booking.setId(5L);
        booking.setStatus("PAID");
        when(entityLocker.lockForUpdate(Booking.class, 5L)).thenReturn(Optional.of(booking));

        assertThrows(BadRequestException.class, () -> bookingService.confirmBooking(5L));

        assertEquals("PAID", booking.getStatus());
        verify(bookingRepository, never()).save(any());
        verifyNoInteractions(emailService);
    }

    @Test
    void confirmBooking_ShouldApprovePendingBooking() {
        Booking booking = new Booking();
        booking.setId(5L);
        booking.setStatus("PENDING");
        booking.setUser(mockUser);
        booking.setTotalPrice(BigDecimal.valueOf(100));
        when(entityLocker.lockForUpdate(Booking.class, 5L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(booking)).thenReturn(booking);

        bookingService.confirmBooking(5L);

        assertEquals("CONFIRMED", booking.getStatus());
        assertNotNull(booking.getApprovedAt());
    }

    @Test
    void getAllBookings_ShouldFilterBeforePaging_WhenStatusGiven() {
        when(bookingRepository.findByStatus(eq("PAID"), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(org.springframework.data.domain.Page.empty());

        bookingService.getAllBookings(0, 15, "PAID");

        verify(bookingRepository, never()).findAll(any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void getAllBookings_ShouldListEverything_WhenStatusBlank() {
        when(bookingRepository.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(org.springframework.data.domain.Page.empty());

        bookingService.getAllBookings(0, 15, "");

        verify(bookingRepository, never()).findByStatus(any(), any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void createBooking_ShouldThrowException_WhenTourIsSoldOut() {
        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        
        mockTour.setStatus("SOLD_OUT");

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));

        assertThrows(BadRequestException.class, () -> bookingService.createBooking(request, 1L));
    }
    
    /** Doan khong nhan khach thi khong co don nao duoc luu, va khach thay dung ly do. */
    @Test
    void createBooking_ShouldSaveNothing_WhenTheDepartureRefuses() {
        LocalDate travelDate = LocalDate.now().plusDays(7);
        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(5);
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(departureService.reserve(10L, travelDate, 5)).thenThrow(new BadRequestException("chỉ còn 2 chỗ trống"));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> bookingService.createBooking(request, 1L));

        assertEquals("chỉ còn 2 chỗ trống", ex.getMessage());
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    /**
     * Dung mot voucher phan tram, tra ve gia cuoi cung ma khach phai tra.
     */
    private BigDecimal priceWithPercentageVoucher(double percentage, BigDecimal maxDiscount) {
        return priceWithPercentageVoucher(percentage, maxDiscount, BigDecimal.valueOf(1_000_000));
    }

    private BigDecimal priceWithPercentageVoucher(double percentage, BigDecimal maxDiscount, BigDecimal unitPrice) {
        mockTour.setPrice(unitPrice);
        myproject.booking_tour.entity.Voucher voucher = percentageVoucher(percentage);
        voucher.setMaxDiscount(maxDiscount);

        bookWithVoucher(voucher);

        org.mockito.ArgumentCaptor<Booking> saved = org.mockito.ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(saved.capture());
        return saved.getValue().getTotalPrice();
    }

    private static myproject.booking_tour.entity.Voucher percentageVoucher(double percentage) {
        myproject.booking_tour.entity.Voucher voucher = new myproject.booking_tour.entity.Voucher();
        voucher.setId(5L);
        voucher.setCode("SALE");
        voucher.setIsActive(true);
        voucher.setUsedCount(0);
        voucher.setDiscountPercentage(percentage);
        return voucher;
    }

    private void bookWithVoucher(myproject.booking_tour.entity.Voucher voucher) {
        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(LocalDate.now().plusDays(7));
        request.setNumberOfPeople(2);
        request.setVoucherCode(" SALE ");

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(voucherRepository.findByCode("SALE")).thenReturn(Optional.of(voucher));
        // Voucher bi tu choi thi khong toi duoc buoc luu don.
        lenient().when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(bookingMapper.toResponse(any(Booking.class))).thenReturn(new BookingResponse());

        bookingService.createBooking(request, 1L);
    }

    /**
     * Admin nhap gio Viet Nam, may chu chay gio UTC. So thang hai gio nay thi
     * voucher nao cung tre 7 tieng, va khuyen mai ngan hon 7 tieng khong ai
     * dung duoc.
     */
    private void bookAtServerTimeWithVoucher(java.time.Duration startsIn, java.time.Duration endsIn) {
        java.time.LocalDateTime vietnamNow = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        myproject.booking_tour.entity.Voucher voucher = percentageVoucher(10);
        voucher.setValidFrom(vietnamNow.plus(startsIn));
        voucher.setValidUntil(vietnamNow.plus(endsIn));

        java.util.TimeZone machineZone = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC")); // giong BookingTourApplication
        try {
            bookWithVoucher(voucher);
        } finally {
            java.util.TimeZone.setDefault(machineZone);
        }
    }

    @Test
    void createBooking_ShouldAcceptAVoucher_AsSoonAsItStartsInVietnam() {
        bookAtServerTimeWithVoucher(java.time.Duration.ofMinutes(-1), java.time.Duration.ofHours(2));

        verify(bookingRepository).save(any(Booking.class));
    }

    @Test
    void createBooking_ShouldRefuseAVoucher_ThatHasNotStartedInVietnam() {
        BadRequestException error = assertThrows(BadRequestException.class,
                () -> bookAtServerTimeWithVoucher(java.time.Duration.ofMinutes(1), java.time.Duration.ofHours(2)));

        assertEquals("Voucher chưa đến thời gian sử dụng", error.getMessage());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBooking_ShouldRefuseAVoucher_AsSoonAsItEndsInVietnam() {
        BadRequestException error = assertThrows(BadRequestException.class,
                () -> bookAtServerTimeWithVoucher(java.time.Duration.ofHours(-9), java.time.Duration.ofMinutes(-1)));

        assertEquals("Voucher đã hết hạn sử dụng", error.getMessage());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void createBooking_ShouldTreatZeroMaxDiscountAsNoCap() {
        // Ô "giảm tối đa" trong form admin mặc định là 0 và số 0 vẫn thỏa
        // required của HTML, nên hầu hết voucher phần trăm đều mang giá trị này.
        // Coi nó là trần thật sẽ kẹp mức giảm về 0: khách thấy trang thanh toán
        // trừ 200.000đ rồi bị tính đủ 2.000.000đ, và lượt voucher vẫn bị trừ.
        assertEquals(0, priceWithPercentageVoucher(10.0, BigDecimal.ZERO)
                .compareTo(BigDecimal.valueOf(1_800_000)));
    }

    @Test
    void createBooking_ShouldStillCapDiscount_WhenMaxDiscountIsSet() {
        // Trần thật vẫn phải chặn: 10% của 2.000.000đ là 200.000đ, quá mức
        // 50.000đ mà admin đặt ra.
        assertEquals(0, priceWithPercentageVoucher(10.0, BigDecimal.valueOf(50_000))
                .compareTo(BigDecimal.valueOf(1_950_000)));
    }

    @Test
    void cancelBooking_ShouldGiveTheSeatsBackToTheDepartureItTook() {
        Booking booking = bookingOfMockUser("PENDING", LocalDate.now().plusDays(7));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));

        bookingService.cancelBooking(99L, 1L);

        assertEquals("CANCELLED", booking.getStatus());
        verify(departureService).release(7L, 3);
    }

    private Booking bookingOfMockUser(String status, LocalDate travelDate) {
        Booking booking = new Booking();
        booking.setId(99L);
        booking.setUser(mockUser);
        booking.setTour(mockTour);
        booking.setDurationDays(1);
        TourSchedule departure = new TourSchedule();
        departure.setId(7L);
        booking.setSchedule(departure);
        booking.setTravelDate(travelDate);
        booking.setNumberOfPeople(3);
        booking.setStatus(status);
        return booking;
    }

    @Test
    void cancelBooking_ShouldRefuseCustomerCancellingAPaidBooking() {
        // Hủy suông sẽ trả lại chỗ và lượt voucher trong khi tiền vẫn nằm ở
        // PayOS, payment vẫn SUCCESS, và không có dấu vết hoàn tiền nào.
        Booking booking = bookingOfMockUser("PAID", LocalDate.now().plusDays(7));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> bookingService.cancelBooking(99L, 1L));

        assertTrue(ex.getMessage().contains("liên hệ bộ phận hỗ trợ"), ex.getMessage());
        assertEquals("PAID", booking.getStatus());
        verify(departureService, never()).release(any(), anyInt());
    }

    @Test
    void cancelBooking_ShouldLetAdminCancelAPaidBooking() {
        myproject.booking_tour.entity.Role adminRole = new myproject.booking_tour.entity.Role();
        adminRole.setName("ADMIN");
        User admin = new User();
        admin.setId(2L);
        admin.setRole(adminRole);

        Booking booking = bookingOfMockUser("PAID", LocalDate.now().plusDays(7));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(userRepository.findById(2L)).thenReturn(Optional.of(admin));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingMapper.toResponse(any(Booking.class))).thenReturn(new BookingResponse());

        bookingService.cancelBooking(99L, 2L);

        assertEquals("CANCELLED", booking.getStatus());
    }

    @Test
    void cancelBooking_ShouldRefuseCancellingATourThatAlreadyDeparted() {
        // Chỗ hoàn lại là chỗ của ngày đã qua nên vô nghĩa, nhưng lượt VOUCHER
        // thì hoàn thật - khách đi tour xong vẫn lấy lại được voucher đã dùng.
        Booking booking = bookingOfMockUser("CONFIRMED", LocalDate.now().minusDays(1));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> bookingService.cancelBooking(99L, 1L));

        assertTrue(ex.getMessage().contains("đã khởi hành"), ex.getMessage());
        verify(departureService, never()).release(any(), anyInt());
    }

    @Test
    void cancelBookingBySystem_ShouldNeverTouchAPaidBooking() {
        Booking booking = bookingOfMockUser("PAID", LocalDate.now().plusDays(7));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));

        assertFalse(bookingService.cancelBookingBySystem(99L, "PayOS báo giao dịch EXPIRED"));

        assertEquals("PAID", booking.getStatus());
        verify(departureService, never()).release(any(), anyInt());
    }

    @Test
    void cancelBookingBySystem_ShouldBeIdempotent_NotRefundSlotsTwice() {
        Booking booking = bookingOfMockUser("CANCELLED", LocalDate.now().plusDays(7));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));

        assertFalse(bookingService.cancelBookingBySystem(99L, "PayOS báo giao dịch CANCELLED"));

        verify(departureService, never()).release(any(), anyInt());
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void cancelBookingBySystem_ShouldNotNeedTheBookingOwnerToStillExist() {
        // Đường hệ thống không đọc bảng users nữa. Trước đây nó truyền chính chủ
        // đơn vào chốt kiểm tra quyền để tự thỏa mãn nó - chốt đó không bảo vệ
        // được gì, chỉ làm việc hủy thất bại khi tài khoản chủ đơn đã bị xóa.
        LocalDate travelDate = LocalDate.now().plusDays(7);
        Booking booking = bookingOfMockUser("CONFIRMED", travelDate);
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        assertTrue(bookingService.cancelBookingBySystem(99L, "quá hạn thanh toán"));

        assertEquals("CANCELLED", booking.getStatus());
        verify(departureService).release(7L, 3);
        verifyNoInteractions(userRepository);
    }

    /** 7% cua 1.999.999 la 139.999,93 - PayOS khong thu duoc phan le. */
    @Test
    void createBooking_ShouldRoundPercentageDiscountToAWholeAmount() {
        // Hai khach x 999.999,5 = 1.999.999
        BigDecimal price = priceWithPercentageVoucher(7, BigDecimal.ZERO, new BigDecimal("999999.5"));

        assertEquals(new BigDecimal("1859999"), price);
    }

    @Test
    void createBooking_ShouldRememberTheTourAsItWasSold() {
        mockTour.setTitle("Đà Nẵng 3 ngày");
        mockTour.setDurationDays(3);
        LocalDate travelDate = LocalDate.now().plusDays(7);
        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(1);
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        TourSchedule departure = new TourSchedule();
        when(departureService.reserve(10L, travelDate, 1)).thenReturn(departure);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.createBooking(request, 1L);

        org.mockito.ArgumentCaptor<Booking> saved = org.mockito.ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(saved.capture());
        assertEquals("Đà Nẵng 3 ngày", saved.getValue().getTourTitle());
        assertEquals(3, saved.getValue().getDurationDays());
        assertSame(departure, saved.getValue().getSchedule());
    }

    /** Voucher giam het: khong con gi de tra, nen duyet xong la xong. */
    @Test
    void confirmBooking_ShouldMarkPaid_WhenThereIsNothingToPay() {
        Booking booking = bookingOfMockUser("PENDING", LocalDate.now().plusDays(7));
        booking.setTotalPrice(new BigDecimal("0.00"));
        booking.setCustomerEmail("khach@test.com");
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(booking)).thenReturn(booking);

        bookingService.confirmBooking(99L);

        assertEquals("PAID", booking.getStatus());
        verify(emailService, never()).sendMessageUsingThymeleafTemplate(any(), any(), eq("payment-reminder"), any());
        verify(emailService).sendMessageUsingThymeleafTemplate(eq("khach@test.com"), any(), eq("booking-confirmation"),
                argThat(model -> !model.containsKey("paymentUrl")));
    }

    /**
     * Dung mau email that chu khong chi soi du lieu truyen vao: email gui o luong
     * chay nen, sai ten bien trong mau thi admin van thay duyet thanh cong con
     * khach khong nhan duoc gi.
     */
    @Test
    void confirmBooking_ShouldEmailTheCustomerALinkToPay() {
        Booking booking = bookingOfMockUser("PENDING", LocalDate.now().plusDays(7));
        booking.setTotalPrice(new BigDecimal("2600.00"));
        booking.setTourTitle("Phố cổ Hội An");
        booking.setCustomerName("<b>Khách</b>");
        booking.setCustomerEmail("khach@test.com");
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(booking)).thenReturn(booking);

        java.util.TimeZone machineZone = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC")); // giong BookingTourApplication
        try {
            bookingService.confirmBooking(99L);
        } finally {
            java.util.TimeZone.setDefault(machineZone);
        }

        org.mockito.ArgumentCaptor<java.util.Map<String, Object>> model = org.mockito.ArgumentCaptor.captor();
        verify(emailService).sendMessageUsingThymeleafTemplate(eq("khach@test.com"), any(), eq("payment-reminder"), model.capture());

        var resolver = new org.thymeleaf.templateresolver.ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        var engine = new org.thymeleaf.spring6.SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        String html = engine.process("email/payment-reminder", new org.thymeleaf.context.Context(null, model.getValue()));

        // Dia chi dau tien khac rong trong FRONTEND_URL, khong bi hai dau "/"
        assertTrue(html.contains("<a href=\"https://example.com/payment/pay/99\""), html);
        assertTrue(html.contains(">https://example.com/payment/pay/99</span>"), html);
        // 24 gio sau khi duyet, doi tu UTC sang gio Viet Nam (+7)
        String deadline = booking.getApprovedAt().plusHours(24 + 7)
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy"));
        assertTrue(html.contains(deadline + " (giờ Việt Nam)"), html);
        assertTrue(html.contains("2.600 VND"), html);
        assertTrue(html.contains("&lt;b&gt;Khách"), html);
    }

    @Test
    void cancelBooking_ShouldGiveTheVoucherUseBack() {
        myproject.booking_tour.entity.Voucher voucher = new myproject.booking_tour.entity.Voucher();
        voucher.setId(5L);
        Booking booking = bookingOfMockUser("PENDING", LocalDate.now().plusDays(7));
        booking.setVoucher(voucher);
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));

        bookingService.cancelBooking(99L, 1L);

        verify(voucherRepository).releaseUse(5L);
        verify(voucherRepository, never()).save(any());
    }
}
