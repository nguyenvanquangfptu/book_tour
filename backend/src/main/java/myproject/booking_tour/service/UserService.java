package myproject.booking_tour.service;

import myproject.booking_tour.dto.request.ChangePasswordRequest;
import myproject.booking_tour.dto.request.RegisterRequest;
import myproject.booking_tour.dto.request.UpdateProfileRequest;
import myproject.booking_tour.dto.response.UserResponse;

import java.util.List;

public interface UserService {
    List<UserResponse> getAllUsers();
    UserResponse getUserById(Long id);
    UserResponse getMyProfile(Long userId);
    /** Khach tu sua ho so. Doi email phai kem mat khau hien tai. */
    UserResponse updateProfile(Long userId, UpdateProfileRequest request);
    UserResponse updateProfileByAdmin(Long userId, UpdateProfileRequest request);
    void changePassword(Long userId, ChangePasswordRequest request);

    UserResponse updateAvatar(Long userId, String avatarUrl);

    void deleteUser(Long id);
}
