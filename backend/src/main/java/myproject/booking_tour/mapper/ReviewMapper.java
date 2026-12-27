package myproject.booking_tour.mapper;

import myproject.booking_tour.dto.request.ReviewRequest;
import myproject.booking_tour.dto.response.ReviewResponse;
import myproject.booking_tour.entity.Review;
import org.springframework.stereotype.Component;

@Component
public class ReviewMapper {

    public Review toEntity(ReviewRequest request) {
        Review review = new Review();
        review.setRating(request.getRating());
        review.setComment(request.getComment());
        return review;
    }

    public ReviewResponse toResponse(Review review) {
        ReviewResponse response = new ReviewResponse();
        response.setId(review.getId());
        // Tour hoac tac gia co the da bi xoa mem. Truoc day chi mot danh gia nhu
        // vay la ca danh sach - trang chi tiet tour, trang chu - tra ve 500.
        if (review.getTour() != null) {
            try {
                response.setTourSlug(review.getTour().getSlug());
                response.setTourId(review.getTour().getId());
            } catch (jakarta.persistence.EntityNotFoundException e) {
                // Khong tra tourId: trang chu se khong tao link toi tour da xoa.
            }
        }
        if (review.getUser() != null) {
            response.setUserId(myproject.booking_tour.utils.ProxyIds.idOf(review.getUser(), myproject.booking_tour.entity.User::getId));
            // KHONG tra username. GET /api/reviews/** la endpoint cong khai, va
            // username la mot nua thong tin dang nhap - voi tai khoan tao qua
            // Google, username CHINH LA dia chi email. Trang chu tung in username
            // lam ten tac gia danh gia, tuc la in email khach ra cho moi nguoi xem.
            try {
                response.setFullName(review.getUser().getFullName());
                response.setAvatar(review.getUser().getAvatar());
            } catch (jakarta.persistence.EntityNotFoundException e) {
                response.setFullName("Người dùng đã bị xóa");
            }
        }
        response.setRating(review.getRating());
        response.setComment(review.getComment());
        response.setCreatedAt(review.getCreatedAt());
        return response;
    }
}
