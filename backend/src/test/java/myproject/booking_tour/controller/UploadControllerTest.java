package myproject.booking_tour.controller;

import myproject.booking_tour.security.JwtService;
import myproject.booking_tour.security.CustomUserDetailsService;

import myproject.booking_tour.service.FileUploadService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UploadController.class)
@AutoConfigureMockMvc(addFilters = false)
class UploadControllerTest {

    @org.springframework.boot.test.mock.mockito.MockBean
    private JwtService jwtService;

    @org.springframework.boot.test.mock.mockito.MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FileUploadService fileUploadService;

    @Test
    void uploadFile_ShouldReturn200() throws Exception {
        MockMultipartFile mockFile = new MockMultipartFile("file", "test.txt", "text/plain", "Hello".getBytes());

        Mockito.when(fileUploadService.uploadFile(any())).thenReturn("http://url");

        mockMvc.perform(multipart("/api/upload")
                .file(mockFile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void uploadFile_ShouldSayWhy_WhenTheFileIsNotAnImage() throws Exception {
        Mockito.when(fileUploadService.uploadFile(any()))
                .thenThrow(new myproject.booking_tour.exception.BadRequestException("Chỉ chấp nhận file ảnh"));

        mockMvc.perform(multipart("/api/upload").file(new MockMultipartFile("file", "a.png", "image/png", new byte[]{1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Chỉ chấp nhận file ảnh"));
    }

    /** Su co cua Cloudinary khong duoc lot nguyen van ra ngoai. */
    @Test
    void uploadFile_ShouldLeakNothing_WhenTheImageStoreFails() throws Exception {
        Mockito.when(fileUploadService.uploadFile(any()))
                .thenThrow(new java.io.IOException("api_key 123456 is disabled"));

        mockMvc.perform(multipart("/api/upload").file(new MockMultipartFile("file", "a.png", "image/png", new byte[]{1})))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Đã có lỗi xảy ra, vui lòng thử lại sau!"));
    }

    @Test
    void uploadMultiple_ShouldRefuseTooManyFiles() throws Exception {
        var request = multipart("/api/upload/multiple");
        for (int i = 0; i < 21; i++) {
            request.file(new MockMultipartFile("files", i + ".png", "image/png", new byte[]{1}));
        }

        mockMvc.perform(request).andExpect(status().isBadRequest());
        Mockito.verifyNoInteractions(fileUploadService);
    }
}
