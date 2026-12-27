package myproject.booking_tour.service;

import myproject.booking_tour.dto.request.CartItemRequest;
import myproject.booking_tour.dto.response.CartItemResponse;
import myproject.booking_tour.dto.response.CartResponse;
import myproject.booking_tour.entity.Cart;
import myproject.booking_tour.entity.CartItem;
import myproject.booking_tour.entity.Tour;
import myproject.booking_tour.entity.User;
import myproject.booking_tour.repository.CartItemRepository;
import myproject.booking_tour.repository.CartRepository;
import myproject.booking_tour.repository.TourRepository;
import myproject.booking_tour.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class CartService {

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private TourRepository tourRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TourService tourService;

    @Transactional
    public CartResponse getCartForUser(Long userId) {
        Cart cart = getOrCreateCart(userId);
        return mapToCartResponse(cart);
    }

    @Transactional
    public CartResponse addToCart(Long userId, CartItemRequest request) {
        // Ba ngoai le duoi day deu la loi cua BEN GOI, khong phai su co he
        // thong. IllegalArgumentException va RuntimeException tran roi vao
        // handler cuoi cua GlobalExceptionHandler: khach nhan 500 kem "Da co
        // loi xay ra, vui long thu lai sau!" nen khong biet minh sai o dau, con
        // log thi day stack trace muc ERROR cua nhung tinh huong hoan toan binh
        // thuong. Thong bao cung chuyen sang tieng Viet cho khop voi phan con
        // lai cua luong dat tour.
        if (request.getGuests() == null || request.getGuests() <= 0) {
            throw new myproject.booking_tour.exception.BadRequestException("Số lượng khách phải lớn hơn 0.");
        }

        Cart cart = getOrCreateCart(userId);
        Tour tour = tourRepository.findById(request.getTourId())
                .orElseThrow(() -> new myproject.booking_tour.exception.ResourceNotFoundException(
                        "Tour not found with id: " + request.getTourId()));

        // Cung dieu kien voi luc dat that (BookingServiceImpl.createBooking).
        // Thieu chot nay thi khach bo duoc tour da ngung ban vao gio, dien het
        // thong tin roi moi bi tu choi o buoc cuoi.
        if (!"ACTIVE".equals(tour.getStatus())) {
            throw new myproject.booking_tour.exception.BadRequestException("Tour này hiện không nhận đặt chỗ.");
        }
        if (request.getStartDate().isBefore(java.time.LocalDate.now())) {
            throw new myproject.booking_tour.exception.BadRequestException("Ngày khởi hành không được nằm trong quá khứ.");
        }

        Optional<CartItem> existingItem = cart.getItems().stream()
                .filter(item -> item.getTour().getId().equals(tour.getId()) && item.getStartDate().equals(request.getStartDate()))
                .findFirst();

        int totalGuests = request.getGuests();
        if (existingItem.isPresent()) {
            totalGuests += existingItem.get().getGuests();
        }

        // Cung mot phep tinh voi trang chi tiet tour va voi luc dat that. Truoc
        // day gio hang chi xem dong lich cua NGAY KHOI HANH: tour 3 ngay ma ngay
        // thu hai da kin van vao gio duoc, roi den luc thanh toan moi bi tu choi.
        int availableSlots = tourService.getAvailableSlots(tour.getId(), request.getStartDate());

        if (totalGuests > availableSlots) {
            throw new myproject.booking_tour.exception.BadRequestException(
                    "Ngày khởi hành này không đủ chỗ cho " + totalGuests + " khách, chỉ còn "
                            + availableSlots + " chỗ trống.");
        }

        if (existingItem.isPresent()) {
            CartItem item = existingItem.get();
            item.setGuests(totalGuests);
        } else {
            CartItem newItem = new CartItem();
            newItem.setCart(cart);
            newItem.setTour(tour);
            newItem.setGuests(request.getGuests());
            newItem.setStartDate(request.getStartDate());
            cart.getItems().add(newItem);
        }

        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Transactional
    public CartResponse removeFromCart(Long userId, Long cartItemId) {
        Cart cart = getOrCreateCart(userId);
        cart.getItems().removeIf(item -> item.getId().equals(cartItemId));
        cartRepository.save(cart);
        return mapToCartResponse(cart);
    }

    @Transactional
    public void clearCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        cart.getItems().clear();
        cartRepository.save(cart);
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new myproject.booking_tour.exception.ResourceNotFoundException(
                            "User not found with id: " + userId));
            Cart newCart = new Cart();
            newCart.setUser(user);
            return cartRepository.save(newCart);
        });
    }

    private CartResponse mapToCartResponse(Cart cart) {
        CartResponse response = new CartResponse();
        response.setId(cart.getId());
        // Bo qua mon co tour da bi xoa mem. Truoc day chi mot mon nhu vay la ca gio
        // hang tra ve 500, va khach khong mo duoc gio de bo no ra.
        java.util.Set<Long> existingTourIds = tourRepository
                .findAllById(cart.getItems().stream().map(item -> item.getTour().getId()).distinct().toList())
                .stream().map(Tour::getId).collect(Collectors.toSet());
        response.setItems(cart.getItems().stream()
                .filter(item -> existingTourIds.contains(item.getTour().getId()))
                .map(this::mapToCartItemResponse).collect(Collectors.toList()));
        return response;
    }

    private CartItemResponse mapToCartItemResponse(CartItem item) {
        CartItemResponse response = new CartItemResponse();
        response.setId(item.getId());
        response.setTourId(item.getTour().getId());
        response.setTourTitle(item.getTour().getTitle());
        response.setPrice(item.getTour().getPrice());
        response.setImageUrl(item.getTour().getImageUrl());
        response.setGuests(item.getGuests());
        response.setStartDate(item.getStartDate());
        return response;
    }
}
