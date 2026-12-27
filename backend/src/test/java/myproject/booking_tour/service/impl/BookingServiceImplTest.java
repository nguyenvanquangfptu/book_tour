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
import myproject.booking_tour.repository.TourScheduleRepository;
import myproject.booking_tour.repository.UserRepository;
import myproject.booking_tour.repository.VoucherRepository;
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
import static org.mockito.ArgumentMatchers.anyLong;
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
    private TourScheduleRepository tourScheduleRepository;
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
        mockTour.setAvailableSlots(10);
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
    
    @Test
    void createBooking_ShouldThrowException_WhenDateInPast() {
        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(LocalDate.now().minusDays(1));
        
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));

        assertThrows(BadRequestException.class, () -> bookingService.createBooking(request, 1L));
    }

    @Test
    void createBooking_ShouldDeductEveryDayOfTour_ThroughAtomicUpdate() {
        LocalDate travelDate = LocalDate.now().plusDays(7);
        mockTour.setDuration("3 ngày 2 đêm");

        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(2);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(tourScheduleRepository.insertIfAbsent(anyLong(), any(LocalDate.class), anyInt())).thenReturn(1);
        when(tourScheduleRepository.deductSlots(anyLong(), any(LocalDate.class), anyInt())).thenReturn(1);
        when(tourScheduleRepository.findFirstByTourIdAndDepartureDate(10L, travelDate))
                .thenReturn(Optional.of(new TourSchedule()));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingMapper.toResponse(any(Booking.class))).thenReturn(new BookingResponse());

        bookingService.createBooking(request, 1L);

        // Tour 3 ngày chiếm chỗ của cả 3 ngày, không chỉ ngày khởi hành.
        for (int i = 0; i < 3; i++) {
            verify(tourScheduleRepository).insertIfAbsent(eq(10L), eq(travelDate.plusDays(i)), eq(10));
            verify(tourScheduleRepository).deductSlots(eq(10L), eq(travelDate.plusDays(i)), eq(2));
        }
        // Không còn đường đọc-sửa-ghi nào chạm vào available_slots.
        verify(tourScheduleRepository, never()).saveAll(any());
        verify(tourScheduleRepository, never()).save(any(TourSchedule.class));
    }

    @Test
    void createBooking_ShouldReportRemainingSlots_WhenDayIsFull() {
        LocalDate travelDate = LocalDate.now().plusDays(7);
        mockTour.setDuration("1 ngày");

        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(5);

        TourSchedule almostFull = new TourSchedule();
        almostFull.setAvailableSlots(2);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(tourScheduleRepository.insertIfAbsent(anyLong(), any(LocalDate.class), anyInt())).thenReturn(0);
        when(tourScheduleRepository.deductSlots(10L, travelDate, 5)).thenReturn(0);
        when(tourScheduleRepository.findFirstByTourIdAndDepartureDate(10L, travelDate))
                .thenReturn(Optional.of(almostFull));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> bookingService.createBooking(request, 1L));

        // Thông báo phải bằng tiếng Việt và nói rõ còn bao nhiêu chỗ, để khách
        // biết đường giảm số người thay vì bấm lại vô ích.
        assertTrue(ex.getMessage().contains("không đủ chỗ"), ex.getMessage());
        assertTrue(ex.getMessage().contains("chỉ còn 2 chỗ trống"), ex.getMessage());
        assertTrue(ex.getMessage()
                .contains(travelDate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))),
                ex.getMessage());
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void createBooking_ShouldStopAtFirstFullDay_OfMultiDayTour() {
        LocalDate travelDate = LocalDate.now().plusDays(7);
        mockTour.setDuration("3 ngày 2 đêm");

        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(4);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(tourScheduleRepository.insertIfAbsent(anyLong(), any(LocalDate.class), anyInt())).thenReturn(0);
        when(tourScheduleRepository.deductSlots(10L, travelDate, 4)).thenReturn(1);
        when(tourScheduleRepository.deductSlots(10L, travelDate.plusDays(1), 4)).thenReturn(0);
        when(tourScheduleRepository.findFirstByTourIdAndDepartureDate(10L, travelDate.plusDays(1)))
                .thenReturn(Optional.of(new TourSchedule()));

        assertThrows(BadRequestException.class, () -> bookingService.createBooking(request, 1L));

        // Ngày thứ 3 không được đụng tới; phần đã trừ của ngày 1 do transaction
        // rollback trả lại.
        verify(tourScheduleRepository, never()).deductSlots(10L, travelDate.plusDays(2), 4);
    }

    /**
     * Dung mot voucher phan tram, tra ve gia cuoi cung ma khach phai tra.
     */
    private BigDecimal priceWithPercentageVoucher(double percentage, BigDecimal maxDiscount) {
        return priceWithPercentageVoucher(percentage, maxDiscount, BigDecimal.valueOf(1_000_000));
    }

    private BigDecimal priceWithPercentageVoucher(double percentage, BigDecimal maxDiscount, BigDecimal unitPrice) {
        LocalDate travelDate = LocalDate.now().plusDays(7);
        mockTour.setDuration("1 ngày");
        mockTour.setPrice(unitPrice);

        myproject.booking_tour.entity.Voucher voucher = new myproject.booking_tour.entity.Voucher();
        voucher.setId(5L);
        voucher.setCode("SALE");
        voucher.setIsActive(true);
        voucher.setUsedCount(0);
        voucher.setDiscountPercentage(percentage);
        voucher.setMaxDiscount(maxDiscount);

        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(2);
        request.setVoucherCode(" SALE ");

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(voucherRepository.findByCode("SALE")).thenReturn(Optional.of(voucher));
        when(tourScheduleRepository.insertIfAbsent(anyLong(), any(LocalDate.class), anyInt())).thenReturn(1);
        when(tourScheduleRepository.deductSlots(anyLong(), any(LocalDate.class), anyInt())).thenReturn(1);
        when(tourScheduleRepository.findFirstByTourIdAndDepartureDate(10L, travelDate))
                .thenReturn(Optional.of(new TourSchedule()));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingMapper.toResponse(any(Booking.class))).thenReturn(new BookingResponse());

        bookingService.createBooking(request, 1L);

        org.mockito.ArgumentCaptor<Booking> saved = org.mockito.ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(saved.capture());
        return saved.getValue().getTotalPrice();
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
    void cancelBooking_ShouldRestoreSlotsForWholeDuration_ThroughAtomicUpdate() {
        LocalDate travelDate = LocalDate.now().plusDays(7);
        // Admin da rut tour xuong 1 ngay SAU khi khach dat: phai hoan theo 3 ngay
        // da tru, khong theo so ngay moi.
        mockTour.setDuration("1 ngày");

        Booking booking = new Booking();
        booking.setDurationDays(3);
        booking.setId(99L);
        booking.setUser(mockUser);
        booking.setTour(mockTour);
        booking.setTravelDate(travelDate);
        booking.setNumberOfPeople(3);
        booking.setStatus("PENDING");

        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingMapper.toResponse(any(Booking.class))).thenReturn(new BookingResponse());

        bookingService.cancelBooking(99L, 1L);

        assertEquals("CANCELLED", booking.getStatus());
        verify(tourScheduleRepository).restoreSlots(10L, travelDate, travelDate.plusDays(2), 3);
        // Đường hoàn chỗ phải cùng cơ chế với đường trừ chỗ, nếu không một lần
        // hủy chạy song song với một lần đặt sẽ ghi đè kết quả của lần đặt.
        verify(tourScheduleRepository, never()).saveAll(any());
    }

    private Booking bookingOfMockUser(String status, LocalDate travelDate) {
        Booking booking = new Booking();
        booking.setId(99L);
        booking.setUser(mockUser);
        booking.setTour(mockTour);
        booking.setDurationDays(1);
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
        verify(tourScheduleRepository, never()).restoreSlots(any(), any(), any(), anyInt());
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
        mockTour.setDuration("1 ngày");
        Booking booking = bookingOfMockUser("CONFIRMED", LocalDate.now().minusDays(1));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> bookingService.cancelBooking(99L, 1L));

        assertTrue(ex.getMessage().contains("đã khởi hành"), ex.getMessage());
        verify(tourScheduleRepository, never()).restoreSlots(any(), any(), any(), anyInt());
    }

    @Test
    void cancelBookingBySystem_ShouldNeverTouchAPaidBooking() {
        Booking booking = bookingOfMockUser("PAID", LocalDate.now().plusDays(7));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));

        assertFalse(bookingService.cancelBookingBySystem(99L, "PayOS báo giao dịch EXPIRED"));

        assertEquals("PAID", booking.getStatus());
        verify(tourScheduleRepository, never()).restoreSlots(any(), any(), any(), anyInt());
    }

    @Test
    void cancelBookingBySystem_ShouldBeIdempotent_NotRefundSlotsTwice() {
        Booking booking = bookingOfMockUser("CANCELLED", LocalDate.now().plusDays(7));
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));

        assertFalse(bookingService.cancelBookingBySystem(99L, "PayOS báo giao dịch CANCELLED"));

        verify(tourScheduleRepository, never()).restoreSlots(any(), any(), any(), anyInt());
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void cancelBookingBySystem_ShouldNotNeedTheBookingOwnerToStillExist() {
        // Đường hệ thống không đọc bảng users nữa. Trước đây nó truyền chính chủ
        // đơn vào chốt kiểm tra quyền để tự thỏa mãn nó - chốt đó không bảo vệ
        // được gì, chỉ làm việc hủy thất bại khi tài khoản chủ đơn đã bị xóa.
        LocalDate travelDate = LocalDate.now().plusDays(7);
        Booking booking = bookingOfMockUser("CONFIRMED", travelDate);
        booking.setDurationDays(2);
        when(entityLocker.lockForUpdate(Booking.class, 99L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        assertTrue(bookingService.cancelBookingBySystem(99L, "quá hạn thanh toán"));

        assertEquals("CANCELLED", booking.getStatus());
        verify(tourScheduleRepository).restoreSlots(10L, travelDate, travelDate.plusDays(1), 3);
        verifyNoInteractions(userRepository);
    }

    @Test
    void createBooking_ShouldReadWeeksAsSevenDays() {
        // "1 tuần" từng rơi vào nhánh "lấy con số đầu tiên" và trả về 1: tour cả
        // tuần mà chỉ giữ chỗ đúng ngày khởi hành.
        LocalDate travelDate = LocalDate.now().plusDays(7);
        mockTour.setDuration("1 tuần");

        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(2);

        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(tourScheduleRepository.insertIfAbsent(anyLong(), any(LocalDate.class), anyInt())).thenReturn(1);
        when(tourScheduleRepository.deductSlots(anyLong(), any(LocalDate.class), anyInt())).thenReturn(1);
        when(tourScheduleRepository.findFirstByTourIdAndDepartureDate(10L, travelDate))
                .thenReturn(Optional.of(new TourSchedule()));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingMapper.toResponse(any(Booking.class))).thenReturn(new BookingResponse());

        bookingService.createBooking(request, 1L);

        for (int i = 0; i < 7; i++) {
            verify(tourScheduleRepository).deductSlots(eq(10L), eq(travelDate.plusDays(i)), eq(2));
        }
        verify(tourScheduleRepository, never()).deductSlots(eq(10L), eq(travelDate.plusDays(7)), eq(2));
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
        mockTour.setDuration("3 ngày 2 đêm");
        LocalDate travelDate = LocalDate.now().plusDays(7);
        BookingRequest request = new BookingRequest();
        request.setTourId(10L);
        request.setTravelDate(travelDate);
        request.setNumberOfPeople(1);
        when(userRepository.findById(1L)).thenReturn(Optional.of(mockUser));
        when(tourRepository.findById(10L)).thenReturn(Optional.of(mockTour));
        when(tourScheduleRepository.deductSlots(anyLong(), any(LocalDate.class), anyInt())).thenReturn(1);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        bookingService.createBooking(request, 1L);

        org.mockito.ArgumentCaptor<Booking> saved = org.mockito.ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(saved.capture());
        assertEquals("Đà Nẵng 3 ngày", saved.getValue().getTourTitle());
        assertEquals(3, saved.getValue().getDurationDays());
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
