package myproject.booking_tour.service.impl;

import myproject.booking_tour.dto.request.ChangePasswordRequest;
import myproject.booking_tour.dto.request.UpdateProfileRequest;
import myproject.booking_tour.dto.response.UserResponse;
import myproject.booking_tour.entity.RefreshToken;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.exception.BadRequestException;
import myproject.booking_tour.exception.ResourceNotFoundException;
import myproject.booking_tour.mapper.UserMapper;
import myproject.booking_tour.repository.BookingRepository;
import myproject.booking_tour.repository.UserRepository;
import myproject.booking_tour.service.RefreshTokenService;
import myproject.booking_tour.service.UserService;
import myproject.booking_tour.repository.AuditLogRepository;
import myproject.booking_tour.entity.AuditLog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogRepository auditLogRepository;
    private final BookingRepository bookingRepository;
    private final RefreshTokenService refreshTokenService;

    @Value("${cloudinary.cloud-name}")
    private String cloudinaryCloudName;

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(userMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getMyProfile(Long userId) {
        return getUserById(userId);
    }

    @Override
    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        return saveProfile(userId, request, true);
    }

    @Override
    @Transactional
    public UserResponse updateProfileByAdmin(Long userId, UpdateProfileRequest request) {
        return saveProfile(userId, request, false);
    }

    private UserResponse saveProfile(Long userId, UpdateProfileRequest request, boolean requirePassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        boolean emailChanged = !user.getEmail().equalsIgnoreCase(request.getEmail());

        // Check if new email is taken by another user
        if (emailChanged && userRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw new BadRequestException("Email is already registered by another account!");
        }

        // Email la noi nhan ma khoi phuc mat khau, nen doi email la doi chu tai
        // khoan. Truoc day chi can access token 15 phut: doi email sang hop thu
        // cua minh, bam "quen mat khau", va tai khoan la cua ke trom vinh vien.
        if (emailChanged && requirePassword && (request.getCurrentPassword() == null
                || !passwordEncoder.matches(request.getCurrentPassword(), user.getPassword()))) {
            throw new BadRequestException("Để đổi email, vui lòng nhập đúng mật khẩu hiện tại.");
        }

        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        // Do not update username and password here for standard profile update

        User updatedUser = userRepository.save(user);
        return userMapper.toResponse(updatedUser);
    }

    @Override
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BadRequestException("Incorrect old password!");
        }

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirmation password do not match!");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        AuditLog log = new AuditLog();
        log.setEntityName("User");
        log.setEntityId(user.getId());
        log.setAction("CHANGE_PASSWORD");
        log.setUserId(userId);
        log.setNewValue("Password has been changed");
        auditLogRepository.save(log);

        // Doi mat khau thi moi phien cu deu phai chet, ke ca phien dang goi.
        // Truoc day chi duong "quen mat khau" lam viec nay: nguoi nghi minh bi lo
        // tai khoan vao doi mat khau, con ke trom van refresh duoc toi 30 ngay.
        refreshTokenService.revokeAllSessions(userId, RefreshToken.RevocationReason.PASSWORD_CHANGE);
    }

    @Override
    @Transactional
    public UserResponse updateAvatar(Long userId, String avatarUrl) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        assertOwnImage(avatarUrl);
        user.setAvatar(avatarUrl);
        return userMapper.toResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        long unfinished = bookingRepository.countUnfinishedByUserId(id, java.time.LocalDate.now());
        if (unfinished > 0) {
            throw new BadRequestException("Tài khoản này còn " + unfinished
                    + " đơn chưa hoàn tất nên không thể xóa.");
        }
        userRepository.delete(user);
        // Khong thu hoi thi lan refresh ke tiep cua tai khoan da xoa thanh loi 500.
        refreshTokenService.revokeAllSessions(id, RefreshToken.RevocationReason.ACCOUNT_DELETED);
    }

    /** Do dai cot users.avatar_url. */
    private static final int MAX_AVATAR_URL_LENGTH = 500;

    /**
     * Anh dai dien chi duoc tro toi kho Cloudinary cua chinh ung dung - noi
     * POST /api/upload vua dat file vao. Nhan URL tuy y thi trinh duyet cua moi
     * nguoi xem danh gia se goi toi may chu do nguoi dung chon.
     */
    private void assertOwnImage(String avatarUrl) {
        String expectedPrefix = "https://res.cloudinary.com/" + cloudinaryCloudName + "/";
        if (avatarUrl == null || avatarUrl.length() > MAX_AVATAR_URL_LENGTH || !avatarUrl.startsWith(expectedPrefix)) {
            throw new BadRequestException("Ảnh đại diện không hợp lệ. Vui lòng tải ảnh lên từ trang cá nhân.");
        }
    }
}
