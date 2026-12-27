package myproject.booking_tour.service;

import lombok.RequiredArgsConstructor;
import myproject.booking_tour.dto.response.DashboardStatsResponse;
import myproject.booking_tour.dto.response.DashboardStatsResponse.MonthlyRevenue;
import myproject.booking_tour.dto.response.DashboardStatsResponse.TopTour;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final BookingRepository bookingRepository;
    private final TourRepository tourRepository;
    private final UserRepository userRepository;

    private static final int TOP_TOURS = 5;

    /**
     * Moi con so deu do database cong. Truoc day ca bang bookings duoc nap len
     * memory ba lan lap, va vi cau nap do JOIN bang tours nen don cua tour da
     * xoa bien khoi doanh thu.
     */
    @Transactional(readOnly = true)
    public DashboardStatsResponse getDashboardStats() {
        List<MonthlyRevenue> revenueByMonth = bookingRepository.sumPaidRevenueByMonth().stream()
                .map(row -> new MonthlyRevenue(
                        String.format("%04d-%02d", row.getRevenueYear(), row.getRevenueMonth()), row.getRevenue()))
                .toList();

        List<TopTour> topTours = bookingRepository.findTopToursByPaidRevenue(PageRequest.of(0, TOP_TOURS)).stream()
                .map(row -> new TopTour(row.getTourId(), row.getTourTitle(), row.getBookings(), row.getRevenue()))
                .toList();

        return new DashboardStatsResponse(
                bookingRepository.sumPaidRevenue(),
                bookingRepository.count(),
                tourRepository.count(),
                userRepository.count(),
                revenueByMonth,
                topTours
        );
    }
}
