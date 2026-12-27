package myproject.booking_tour.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import myproject.booking_tour.dto.TourItineraryDto;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TourResponse {
    private Long id;
    private String slug;
    private String title;
    private String destination;
    private String description;
    private BigDecimal price;
    private String duration;
    private Integer durationDays;
    private String imageUrl;

    private Integer maxPeople;
    /** Ngay khoi hanh gan nhat con cho. Chi co trong ket qua tim kiem. */
    private java.time.LocalDate nextDeparture;
    private String status;
    private String tourType;
    private String transport;
    private Integer bookedCount;
    private Integer reviewCount;
    private Double rating;
    private List<AccommodationResponse> accommodations;
    private List<UtilityResponse> utilities;
    private List<String> highlights;
    private List<String> images;
    private List<TourItineraryDto> itinerary;
}
