package myproject.booking_tour.repository;

import myproject.booking_tour.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByTourId(Long tourId);
    List<Review> findTop10ByOrderByCreatedAtDesc();

    @org.springframework.data.jpa.repository.Query("SELECT r FROM Review r WHERE r.user.id = :userId AND r.tour.id = :tourId")
    java.util.Optional<Review> findByUserAndTour(@org.springframework.data.repository.query.Param("userId") Long userId,
                                                 @org.springframework.data.repository.query.Param("tourId") Long tourId);
}
