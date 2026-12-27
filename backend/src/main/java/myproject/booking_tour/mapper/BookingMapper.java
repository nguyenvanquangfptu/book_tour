package myproject.booking_tour.mapper;

import myproject.booking_tour.dto.response.BookingResponse;
import myproject.booking_tour.entity.Booking;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.repository.ReviewRepository;
import myproject.booking_tour.service.DepartureService;
import myproject.booking_tour.utils.ProxyIds;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class BookingMapper {

    @Autowired
    private ReviewRepository reviewRepository;

    public BookingResponse toResponse(Booking booking) {
        if (booking == null) {
            return null;
        }
        Long userId = ProxyIds.idOf(booking.getUser(), User::getId);
        Long tourId = ProxyIds.idOf(booking.getTour(), Tour::getId);

        BookingResponse response = new BookingResponse();
        response.setId(booking.getId());
        response.setNumberOfPeople(booking.getNumberOfPeople());
        response.setTotalPrice(booking.getTotalPrice());
        response.setStatus(booking.getStatus());
        response.setBookingDate(booking.getBookingDate());
        response.setTravelDate(booking.getTravelDate());
        if (booking.getTravelDate() != null && booking.getDurationDays() != null) {
            response.setReturnDate(DepartureService.returnDate(booking.getTravelDate(), booking.getDurationDays()));
        }

        try {
            if (booking.getUser() != null) {
                response.setUserId(userId);
                // Ten nguoi lien he la ten khach GO O TRANG THANH TOAN, luu tren
                // chinh booking - cung cho voi email va so dien thoai ben duoi.
                // Truoc day dong nay luon lay ten TAI KHOAN, nen ai dat ho nguoi
                // khac (bo me, cong ty) thi admin thay ten nguoi dat ghep voi so
                // dien thoai cua nguoi di, va goi nham nguoi. Ten tai khoan chi
                // con la gia tri du phong cho booking cu khong luu ten.
                response.setCustomerName(booking.getCustomerName() != null && !booking.getCustomerName().isBlank()
                        ? booking.getCustomerName()
                        : booking.getUser().getFullName());
            }
        } catch (jakarta.persistence.EntityNotFoundException e) {
            response.setCustomerName("Người dùng đã bị xóa");
        } catch (Exception e) {
            response.setCustomerName("Lỗi tải thông tin");
        }

        // Ten tour lay tu ban chup luc dat nen con ca khi tour da bi xoa. Slug va
        // diem den chi dung de mo trang tour, tour xoa roi thi khong co.
        response.setTourTitle(booking.getTourTitle());
        if (booking.getTour() != null) {
            response.setTourId(tourId);
            try {
                response.setTourSlug(booking.getTour().getSlug());
                response.setDestination(booking.getTour().getDestination());
            } catch (jakarta.persistence.EntityNotFoundException e) {
                // Tour da bi xoa mem.
            }
        }

        response.setCustomerEmail(booking.getCustomerEmail());
        response.setCustomerPhone(booking.getCustomerPhone());
        response.setNote(booking.getNote());
        
        // Hoi dung MOT danh gia cua khach nay. Truoc day moi don trong danh sach
        // nap TAT CA danh gia cua tour roi loc trong Java.
        response.setReviewed(false);
        if (userId != null && tourId != null) {
            reviewRepository.findByUserAndTour(userId, tourId)
                    .ifPresent(review -> {
                        response.setReviewed(true);
                        response.setReviewId(review.getId());
                        response.setReviewRating(review.getRating());
                        response.setReviewComment(review.getComment());
                    });
        }

        return response;
    }
}
