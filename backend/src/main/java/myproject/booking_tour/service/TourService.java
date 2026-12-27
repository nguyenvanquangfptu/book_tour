package myproject.booking_tour.service;

import myproject.booking_tour.dto.request.TourRequest;
import myproject.booking_tour.dto.response.PageResponse;
import myproject.booking_tour.dto.response.TourResponse;
import myproject.booking_tour.dto.response.PopularDestinationResponse;

import java.math.BigDecimal;
import java.util.List;

public interface TourService {

    TourResponse getTourById(Long id);
    TourResponse getTourBySlug(String slug);
    List<TourResponse> searchTours(String keyword);
    PageResponse<TourResponse> searchAndFilterTours(String keyword, String destination, java.time.LocalDate departFrom, java.time.LocalDate returnBy, Integer guests, BigDecimal minPrice, BigDecimal maxPrice, String status, List<String> tourTypes, List<String> transports, int page, int size, String sortBy, String sortDir);
    TourResponse createTour(TourRequest request);
    TourResponse updateTour(Long id, TourRequest request);
    void deleteTour(Long id);
    List<PopularDestinationResponse> getPopularDestinations(int limit);
    myproject.booking_tour.dto.response.TourOptionsResponse getTourOptions();
    List<TourResponse> getDeletedTours();
    void restoreTour(Long id);
    TourResponse changeStatus(Long id, String status);
}
