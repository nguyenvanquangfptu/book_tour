package myproject.booking_tour.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import myproject.booking_tour.dto.request.OpenDeparturesRequest;
import myproject.booking_tour.dto.request.UpdateDepartureRequest;
import myproject.booking_tour.dto.response.ApiResponse;
import myproject.booking_tour.dto.response.DepartureResponse;
import myproject.booking_tour.service.DepartureService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Lich khoi hanh cua tour. SecurityConfig chi cho ADMIN vao /api/admin/**. */
@RestController
@RequestMapping("/api/admin/tours/{tourId}/departures")
@RequiredArgsConstructor
public class AdminDepartureController {

    private final DepartureService departureService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<DepartureResponse>>> getDepartures(@PathVariable Long tourId) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Lấy lịch khởi hành thành công",
                departureService.getDepartures(tourId)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> openDepartures(
            @PathVariable Long tourId, @Valid @RequestBody OpenDeparturesRequest request) {
        DepartureService.OpenResult result = departureService.openDepartures(tourId, request);
        String message = "Đã mở " + result.created() + " đoàn"
                + (result.skipped() > 0 ? ", bỏ qua " + result.skipped() + " ngày đã có đoàn." : ".");
        return ResponseEntity.ok(new ApiResponse<>(true, message, null));
    }

    @PutMapping("/{departureId}")
    public ResponseEntity<ApiResponse<DepartureResponse>> updateDeparture(
            @PathVariable Long tourId, @PathVariable Long departureId,
            @Valid @RequestBody UpdateDepartureRequest request) {
        return ResponseEntity.ok(new ApiResponse<>(true, "Đã cập nhật đoàn khởi hành",
                departureService.updateDeparture(tourId, departureId, request)));
    }

    @DeleteMapping("/{departureId}")
    public ResponseEntity<ApiResponse<Void>> deleteDeparture(@PathVariable Long tourId, @PathVariable Long departureId) {
        departureService.deleteDeparture(tourId, departureId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Đã xóa đoàn khởi hành", null));
    }
}
