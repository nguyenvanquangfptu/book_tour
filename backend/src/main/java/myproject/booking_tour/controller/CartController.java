package myproject.booking_tour.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import myproject.booking_tour.dto.request.CartItemRequest;
import myproject.booking_tour.dto.response.ApiResponse;
import myproject.booking_tour.dto.response.CartResponse;
import myproject.booking_tour.service.CartService;
import myproject.booking_tour.security.SecurityUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public ResponseEntity<ApiResponse<CartResponse>> getCart() {
        Long userId = SecurityUtil.requireCurrentUserId();
        CartResponse cart = cartService.getCartForUser(userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Lấy giỏ hàng thành công", cart));
    }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<CartResponse>> addToCart(@Valid @RequestBody CartItemRequest request) {
        Long userId = SecurityUtil.requireCurrentUserId();
        CartResponse cart = cartService.addToCart(userId, request);
        return ResponseEntity.ok(new ApiResponse<>(true, "Thêm vào giỏ hàng thành công", cart));
    }

    @DeleteMapping("/remove/{itemId}")
    public ResponseEntity<ApiResponse<CartResponse>> removeFromCart(@PathVariable Long itemId) {
        Long userId = SecurityUtil.requireCurrentUserId();
        CartResponse cart = cartService.removeFromCart(userId, itemId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Đã xóa khỏi giỏ hàng", cart));
    }

    @DeleteMapping("/clear")
    public ResponseEntity<ApiResponse<Void>> clearCart() {
        Long userId = SecurityUtil.requireCurrentUserId();
        cartService.clearCart(userId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Đã làm sạch giỏ hàng", null));
    }
}
