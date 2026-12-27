package myproject.booking_tour.config;

import myproject.booking_tour.dto.response.VoucherResponse;
import myproject.booking_tour.entity.Role;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.repository.RoleRepository;
import myproject.booking_tour.repository.UserRepository;
import myproject.booking_tour.security.JwtService;
import myproject.booking_tour.service.VoucherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Luat phan quyen trong SecurityConfig, chay qua bo loc that.
 *
 * Cac test controller deu tat filter (addFilters = false), nen truoc day khong
 * co gi kiem tra cac dong requestMatchers - moi lo hong o day chi lo ra khi co
 * nguoi goi thu.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    private static final String CUSTOMER_USERNAME = "security-test-customer";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;

    @MockBean
    private VoucherService voucherService;

    @org.springframework.beans.factory.annotation.Value("${app.admin.username}")
    private String adminUsername;

    @BeforeEach
    void ensureCustomerExists() {
        if (userRepository.existsByUsername(CUSTOMER_USERNAME)) {
            return;
        }
        Role customerRole = roleRepository.findByName("CUSTOMER").orElseThrow();
        User customer = new User();
        customer.setUsername(CUSTOMER_USERNAME);
        customer.setPassword("not-used");
        customer.setEmail("security-test-customer@test.com");
        customer.setFullName("Security Test");
        customer.setRole(customerRole);
        userRepository.save(customer);
    }

    private String bearer(String username) {
        return "Bearer " + jwtService.generateToken(username);
    }

    @Test
    void customer_ShouldNotBeAbleToListEveryVoucher() throws Exception {
        mockMvc.perform(get("/api/vouchers").header("Authorization", bearer(CUSTOMER_USERNAME)))
                .andExpect(status().isForbidden());
        Mockito.verifyNoInteractions(voucherService);
    }

    @Test
    void customer_ShouldNotBeAbleToReadVouchersById() throws Exception {
        mockMvc.perform(get("/api/vouchers/1").header("Authorization", bearer(CUSTOMER_USERNAME)))
                .andExpect(status().isForbidden());
    }

    @Test
    void customer_ShouldStillLookUpTheCodeTheyWereGiven() throws Exception {
        Mockito.when(voucherService.getVoucherByCode("SUMMER")).thenReturn(new VoucherResponse());

        mockMvc.perform(get("/api/vouchers/code/SUMMER").header("Authorization", bearer(CUSTOMER_USERNAME)))
                .andExpect(status().isOk());
    }

    /**
     * Tai khoan bi xoa trong luc access token con han: trang cong khai van phai
     * mo duoc, endpoint can dang nhap tra 401 de frontend dang xuat.
     */
    @Test
    void tokenOfADeletedAccount_ShouldActLikeNoToken() throws Exception {
        User doomed = new User();
        doomed.setUsername("security-test-deleted");
        doomed.setPassword("not-used");
        doomed.setEmail("security-test-deleted@test.com");
        doomed.setFullName("Deleted");
        doomed.setRole(roleRepository.findByName("CUSTOMER").orElseThrow());
        userRepository.save(doomed);
        String token = bearer("security-test-deleted");
        userRepository.delete(doomed);

        mockMvc.perform(get("/api/reviews/recent").header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/bookings/my-bookings").header("Authorization", token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void admin_ShouldStillListVouchers() throws Exception {
        Mockito.when(voucherService.getAllVouchers()).thenReturn(List.of());

        mockMvc.perform(get("/api/vouchers").header("Authorization", bearer(adminUsername)))
                .andExpect(status().isOk());
    }

    /** Truoc day chi /api/admin/dashboard bi khoa, endpoint quan tri moi roi vao "da dang nhap la duoc". */
    @Test
    void onlyAdmins_ShouldManageDepartures() throws Exception {
        var url = "/api/admin/tours/999999/departures";
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
        // Phai la JSON do chinh minh ghi: sendError(403) mac dinh qua Tomcat that thanh 401.
        mockMvc.perform(get(url).header("Authorization", bearer(CUSTOMER_USERNAME)))
                .andExpect(status().isForbidden())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.message").value("Bạn không có quyền thực hiện thao tác này."));
        for (var method : List.of(org.springframework.http.HttpMethod.POST, org.springframework.http.HttpMethod.PUT,
                org.springframework.http.HttpMethod.DELETE)) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(method, url + "/1")
                            .contentType("application/json").content("{}")
                            .header("Authorization", bearer(CUSTOMER_USERNAME)))
                    .andExpect(status().isForbidden());
        }
        // Qua duoc cua phan quyen thi moi toi luot "khong co tour nay".
        mockMvc.perform(get(url).header("Authorization", bearer(adminUsername))).andExpect(status().isNotFound());
        // Khach vang lai xem duoc lich khoi hanh cong khai.
        mockMvc.perform(get("/api/tours/999999/departures")).andExpect(status().isNotFound());
    }

    /** Tin nhan chua ten, email va noi dung cua khach khac. */
    @Test
    void onlyAdmins_ShouldReadAndUpdateContactMessages() throws Exception {
        var statusUrl = "/api/contacts/999999/status?status=RESOLVED";
        mockMvc.perform(get("/api/contacts")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/contacts").header("Authorization", bearer(CUSTOMER_USERNAME))).andExpect(status().isForbidden());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(statusUrl)
                .header("Authorization", bearer(CUSTOMER_USERNAME))).andExpect(status().isForbidden());

        mockMvc.perform(get("/api/contacts").header("Authorization", bearer(adminUsername))).andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(statusUrl)
                .header("Authorization", bearer(adminUsername))).andExpect(status().isNotFound());
    }

    @Test
    void customer_ShouldNotBeAbleToUploadInBulk() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/upload/multiple")
                        .file(new org.springframework.mock.web.MockMultipartFile("files", new byte[]{1}))
                        .header("Authorization", bearer(CUSTOMER_USERNAME)))
                .andExpect(status().isForbidden());
    }

    /** Loi cua ben goi phai la 4xx. Truoc day ca nam deu la 500 kem stack trace. */
    @Test
    void callerMistakes_ShouldNotLookLikeServerErrors() throws Exception {
        var post = "/api/auth/login";
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/forgot-password"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/forgot-password")
                        .param("email", "khong-phai-email"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(post)
                        .contentType("application/json").content("{hong"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(post)
                        .contentType("text/plain").content("x"))
                .andExpect(status().isUnsupportedMediaType());
        mockMvc.perform(get("/api/auth/khong-co-duong-dan-nay"))
                .andExpect(status().isNotFound());
    }
}
