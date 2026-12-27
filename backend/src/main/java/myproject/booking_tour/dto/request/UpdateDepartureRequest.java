package myproject.booking_tour.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UpdateDepartureRequest {
    @NotNull(message = "Vui lòng nhập sức chứa")
    @Min(value = 1, message = "Sức chứa phải lớn hơn 0")
    private Integer capacity;

    @NotNull(message = "Vui lòng chọn trạng thái")
    @Pattern(regexp = "OPEN|CLOSED", message = "Trạng thái đoàn không hợp lệ. Chỉ chấp nhận: OPEN, CLOSED.")
    private String status;
}
