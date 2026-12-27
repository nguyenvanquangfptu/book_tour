package myproject.booking_tour.service;

import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Payment;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.EntityLocker;
import myproject.booking_tour.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PayOSReconciliationServiceTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private EntityLocker entityLocker;

    @InjectMocks
    private PayOSReconciliationService reconciliationService;

    private Payment payment;
    private Booking booking;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(7L);

        booking = new Booking();
        booking.setId(42L);
        booking.setUser(user);
        booking.setStatus("CONFIRMED");

        payment = new Payment();
        payment.setId(1L);
        payment.setOrderCode("1001");
        payment.setPaymentStatus("PENDING");
        payment.setBooking(booking);

        lenient().when(entityLocker.lockForUpdate(Booking.class, 42L)).thenReturn(Optional.of(booking));
        lenient().when(entityLocker.lockForUpdate(Payment.class, 1L)).thenReturn(Optional.of(payment));
    }

    @Test
    void shouldMarkPaid_WhenPayOSSaysPaid() {
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertTrue(reconciliationService.applyStatus(1L, "PAID"));

        assertEquals("PAID", booking.getStatus());
        assertEquals("SUCCESS", payment.getPaymentStatus());
        verify(bookingRepository).save(booking);
        verify(paymentRepository).save(payment);
    }

    /**
     * Khach bam "Huy" tren trang PayOS de quay lai chon ngan hang khac, hoac
     * link het han: do la chuyen cua LINK. Truoc day don bi huy theo ngay lap
     * tuc va cho bi tra lai, du con nguyen han 24 gio.
     */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"CANCELLED", "EXPIRED", "FAILED"})
    void shouldFailOnlyThePayment_WhenTheLinkIsDead(String payOSStatus) {
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertTrue(reconciliationService.applyStatus(1L, payOSStatus));

        assertEquals("FAILED", payment.getPaymentStatus());
        assertEquals("CONFIRMED", booking.getStatus());
        verifyNoInteractions(bookingRepository);
    }

    @Test
    void shouldNotTouchAPaidBooking_WhenItsOtherLinkExpires() {
        booking.setStatus("PAID");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertTrue(reconciliationService.applyStatus(1L, "EXPIRED"));

        assertEquals("FAILED", payment.getPaymentStatus());
        assertEquals("PAID", booking.getStatus());
    }

    /** Hai link cho cung mot don, khach tra ca hai: tien thu hai van phai co ban ghi. */
    @Test
    void shouldRecordTheSecondPayment_WhenBookingIsAlreadyPaid() {
        booking.setStatus("PAID");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertTrue(reconciliationService.applyStatus(1L, "PAID"));

        assertEquals("SUCCESS", payment.getPaymentStatus());
        assertEquals("PAID", booking.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    /** Da ghi FAILED nhung PayOS bao da nhan tien: loi PayOS la dung. */
    @Test
    void shouldBelievePayOS_WhenMoneyArrivesOnAPaymentMarkedFailed() {
        payment.setPaymentStatus("FAILED");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertTrue(reconciliationService.applyStatus(1L, "PAID"));

        assertEquals("SUCCESS", payment.getPaymentStatus());
        assertEquals("PAID", booking.getStatus());
    }

    /**
     * Webhook va endpoint /verify cung chay song song voi cong viec dinh ky nay.
     * Giua luc scheduler liet ke danh sach va luc ghi, mot trong hai duong kia
     * co the da xu ly xong - luc do khong duoc dung vao nua.
     */
    @Test
    void shouldDoNothing_WhenPaymentNoLongerPending() {
        payment.setPaymentStatus("SUCCESS");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertFalse(reconciliationService.applyStatus(1L, "PAID"));

        verify(paymentRepository, never()).save(any());
        verify(bookingRepository, never()).save(any());
    }

    /**
     * Don bi huy (qua han, khach huy, admin huy) roi tien moi ve qua link cu.
     * Luc huy, so cho va luot voucher da duoc tra lai - co the da ban cho nguoi
     * khac. Lat don sang PAID la ban vuot suc chua ma khong ai hay.
     */
    @Test
    void shouldRecordTheMoney_ButNotReviveACancelledBooking_WhenPaymentArrivesLate() {
        booking.setStatus("CANCELLED");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertTrue(reconciliationService.applyStatus(1L, "PAID"));

        assertEquals("SUCCESS", payment.getPaymentStatus(), "Tien da vao that - phai co ban ghi");
        assertEquals("CANCELLED", booking.getStatus());
        verify(paymentRepository).save(payment);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void shouldLeaveAlone_WhenPayOSSaysUnderpaid() {
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertFalse(reconciliationService.applyStatus(1L, "UNDERPAID"));

        assertEquals("PENDING", payment.getPaymentStatus());
        assertEquals("CONFIRMED", booking.getStatus());
        verifyNoInteractions(bookingRepository);
    }

    @Test
    void shouldLeaveAlone_WhenPayOSStillPending() {
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));

        assertFalse(reconciliationService.applyStatus(1L, "PENDING"));

        assertEquals("PENDING", payment.getPaymentStatus());
        assertEquals("CONFIRMED", booking.getStatus());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void shouldDoNothing_WhenPaymentMissing() {
        when(paymentRepository.findById(anyLong())).thenReturn(Optional.empty());

        assertFalse(reconciliationService.applyStatus(99L, "PAID"));

        verifyNoInteractions(entityLocker, bookingRepository);
    }
}
