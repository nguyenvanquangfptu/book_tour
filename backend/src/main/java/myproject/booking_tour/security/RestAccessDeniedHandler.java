package myproject.booking_tour.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Tra 403 khi da dang nhap nhung khong du quyen.
 *
 * Handler mac dinh goi sendError(403): Tomcat chuyen tiep sang /error, ma
 * /error cung doi dang nhap va lan chuyen tiep do khong con danh tinh, nen
 * trinh duyet nhan 401 "het phien". Frontend hieu 401 la phai lam moi phien roi
 * dang xuat - xem RestAuthenticationEntryPoint.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                "{\"success\":false,\"message\":\"Bạn không có quyền thực hiện thao tác này.\",\"data\":null}");
    }
}
