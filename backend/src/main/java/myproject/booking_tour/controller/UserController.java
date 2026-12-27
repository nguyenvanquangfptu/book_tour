package myproject.booking_tour.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import myproject.booking_tour.dto.request.ChangePasswordRequest;
import myproject.booking_tour.dto.request.RegisterRequest;
import myproject.booking_tour.dto.request.UpdateProfileRequest;
import myproject.booking_tour.dto.response.ApiResponse;
import myproject.booking_tour.dto.response.UserResponse;
import myproject.booking_tour.service.UserService;
import myproject.booking_tour.security.RefreshCookieFactory;
import myproject.booking_tour.security.SecurityUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final RefreshCookieFactory refreshCookieFactory;

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {
        List<UserResponse> users = userService.getAllUsers();
        return ResponseEntity.ok(new ApiResponse<>(true, "Retrieved all users successfully!", users));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        UserResponse user = userService.getUserById(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Retrieved user details successfully!", user));
    }

    // --- Customer APIs ---

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<UserResponse>> getMyProfile() {
        Long userId = SecurityUtil.requireCurrentUserId();
        UserResponse profile = userService.getMyProfile(userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Profile retrieved successfully!", profile));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserResponse>> updateMyProfile(@Valid @RequestBody UpdateProfileRequest request) {
        Long userId = SecurityUtil.requireCurrentUserId();
        UserResponse user = userService.updateProfile(userId, request);
        return ResponseEntity.ok(new ApiResponse<>(true, "Profile updated successfully!", user));
    }

    @PutMapping("/profile/change-password")
    public ResponseEntity<ApiResponse<Void>> changeMyPassword(@Valid @RequestBody ChangePasswordRequest request) {
        Long userId = SecurityUtil.requireCurrentUserId();
        userService.changePassword(userId, request);
        // Moi phien deu da bi thu hoi, ke ca phien dang goi request nay.
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.expired().toString())
                .body(new ApiResponse<>(true, "Password changed successfully!", null));
    }

    @PutMapping("/profile/avatar")
    public ResponseEntity<ApiResponse<UserResponse>> updateMyAvatar(@RequestParam String avatarUrl) {
        Long userId = SecurityUtil.requireCurrentUserId();
        UserResponse user = userService.updateAvatar(userId, avatarUrl);
        return ResponseEntity.ok(new ApiResponse<>(true, "Avatar updated successfully!", user));
    }

    // --- Admin APIs ---

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateProfileAdmin(@PathVariable Long id, @Valid @RequestBody UpdateProfileRequest request) {
        UserResponse user = userService.updateProfileByAdmin(id, request);
        return ResponseEntity.ok(new ApiResponse<>(true, "Profile updated successfully by admin!", user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "User deleted successfully!", null));
    }
}
