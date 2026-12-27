package myproject.booking_tour.controller;

import lombok.RequiredArgsConstructor;
import myproject.booking_tour.dto.response.ApiResponse;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.service.FileUploadService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Khong bat ngoai le o day: file sai la BadRequestException (400 kem ly do),
 * con su co mang hay Cloudinary thi GlobalExceptionHandler ghi log va tra 500
 * voi thong bao chung. Truoc day khoi catch tra nguyen van loi cua Cloudinary ra
 * ngoai duoi dang 400.
 */
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private static final int MAX_FILES = 20;

    private final FileUploadService fileUploadService;

    @PostMapping
    public ResponseEntity<ApiResponse<String>> uploadFile(@RequestParam("file") MultipartFile file) throws IOException {
        String url = fileUploadService.uploadFile(file);
        return ResponseEntity.ok(new ApiResponse<>(true, "File uploaded successfully!", url));
    }

    /** Chi admin - xem SecurityConfig. */
    @PostMapping("/multiple")
    public ResponseEntity<ApiResponse<List<String>>> uploadMultipleFiles(@RequestParam("files") List<MultipartFile> files) throws IOException {
        if (files.size() > MAX_FILES) {
            throw new BadRequestException("Mỗi lần chỉ tải lên được tối đa " + MAX_FILES + " ảnh.");
        }
        List<String> urls = new ArrayList<>();
        for (MultipartFile file : files) {
            urls.add(fileUploadService.uploadFile(file));
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "Files uploaded successfully!", urls));
    }
}
