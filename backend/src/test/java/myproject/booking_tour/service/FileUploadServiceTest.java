package myproject.booking_tour.service;

import com.cloudinary.Cloudinary;
import myproject.booking_tour.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.unit.DataSize;

import java.util.HexFormat;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileUploadServiceTest {

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private Cloudinary cloudinary;

    private FileUploadService service;

    @BeforeEach
    void setUp() {
        service = new FileUploadService(cloudinary);
        ReflectionTestUtils.setField(service, "maxFileSize", DataSize.ofMegabytes(5));
    }

    @ParameterizedTest
    @CsvSource({
            "image/jpeg, FFD8FFE000104A46",
            "image/png,  89504E470D0A1A0A00",
            "image/gif,  47494638396101",
            "image/webp, 524946462400000057454250565038"})
    void shouldAcceptRealImages(String contentType, String header) throws Exception {
        when(cloudinary.uploader().upload(any(), anyMap())).thenReturn(Map.of("secure_url", "https://img"));

        assertEquals("https://img", service.uploadFile(
                new MockMultipartFile("file", "a", contentType, HexFormat.of().parseHex(header))));
    }

    /** Content-Type do client tu khai: mot trang HTML doi ten thanh .png van la HTML. */
    @Test
    void shouldRefuseAFileThatOnlyClaimsToBeAnImage() {
        MockMultipartFile fake = new MockMultipartFile("file", "a.png", "image/png", "<html><script>".getBytes());

        assertThrows(BadRequestException.class, () -> service.uploadFile(fake));
        verifyNoInteractions(cloudinary);
    }

    @Test
    void shouldRefuseAFileTooShortToTell() {
        assertThrows(BadRequestException.class,
                () -> service.uploadFile(new MockMultipartFile("file", "a.png", "image/png", new byte[]{(byte) 0x89})));
    }
}
