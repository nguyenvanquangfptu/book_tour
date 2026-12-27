package myproject.booking_tour.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartureResponse {
    private Long id;
    private LocalDate departureDate;
    private LocalDate returnDate;
    private Integer capacity;
    private Integer availableSlots;
    private String status;
    /** Khach dat duoc ngay luc nay: doan con mo, con cho va chua qua han dat. */
    private boolean bookable;
}
