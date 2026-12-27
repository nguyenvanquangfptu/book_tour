package myproject.booking_tour.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** Mo nhieu doan mot luc: moi ngay trong khoang from..to roi vao cac thu da chon. */
@Data
public class OpenDeparturesRequest {
    @NotNull(message = "Vui lòng chọn ngày bắt đầu")
    private LocalDate from;

    @NotNull(message = "Vui lòng chọn ngày kết thúc")
    private LocalDate to;

    @NotEmpty(message = "Vui lòng chọn ít nhất một thứ trong tuần")
    private Set<DayOfWeek> weekdays;

    /** De trong thi lay so khach toi da cua tour. */
    @Min(value = 1, message = "Sức chứa phải lớn hơn 0")
    private Integer capacity;
}
