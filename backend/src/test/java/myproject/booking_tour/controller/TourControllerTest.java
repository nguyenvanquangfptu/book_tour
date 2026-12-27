package myproject.booking_tour.controller;

import myproject.booking_tour.security.JwtService;
import myproject.booking_tour.security.CustomUserDetailsService;

import com.fasterxml.jackson.databind.ObjectMapper;
import myproject.booking_tour.dto.request.TourRequest;
import myproject.booking_tour.dto.response.TourResponse;
import myproject.booking_tour.dto.response.PageResponse;
import myproject.booking_tour.dto.response.PopularDestinationResponse;
import myproject.booking_tour.service.DepartureService;
import myproject.booking_tour.service.TourService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TourController.class)
@AutoConfigureMockMvc(addFilters = false)
class TourControllerTest {

    @org.springframework.boot.test.mock.mockito.MockBean
    private JwtService jwtService;

    @org.springframework.boot.test.mock.mockito.MockBean
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TourService tourService;

    @MockBean
    private DepartureService departureService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void getPopularDestinations_ShouldReturn200() throws Exception {
        Mockito.when(tourService.getPopularDestinations(4)).thenReturn(List.of(new PopularDestinationResponse()));

        mockMvc.perform(get("/api/tours/popular-destinations?limit=4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void getTourById_ShouldReturn200() throws Exception {
        Mockito.when(tourService.getTourById(1L)).thenReturn(new TourResponse());

        mockMvc.perform(get("/api/tours/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void searchAndFilterTours_ShouldReturn200() throws Exception {
        PageResponse<TourResponse> pageResponse = new PageResponse<>();
        Mockito.when(tourService.searchAndFilterTours(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyInt(), any(), any()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/tours/search?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void createTour_ShouldReturn200() throws Exception {
        TourRequest request = new TourRequest();
        request.setTitle("New Tour");
        request.setPrice(new java.math.BigDecimal("100.00"));
        request.setDurationDays(3);

        Mockito.when(tourService.createTour(any(TourRequest.class))).thenReturn(new TourResponse());

        mockMvc.perform(post("/api/tours")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    /** Khong co so ngay thi khong tinh duoc ngay ve cua doan nao. */
    @Test
    void createTour_ShouldRequireTheNumberOfDays() throws Exception {
        TourRequest request = new TourRequest();
        request.setTitle("New Tour");
        request.setPrice(new java.math.BigDecimal("100.00"));

        for (Integer days : new Integer[]{null, 0, 366}) {
            request.setDurationDays(days);
            mockMvc.perform(post("/api/tours")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }
        Mockito.verifyNoInteractions(tourService);
    }

    @Test
    void searchAndFilterTours_ShouldPassTheChosenDatesOn() throws Exception {
        mockMvc.perform(get("/api/tours/search?departFrom=2027-01-10&returnBy=2027-01-15&guests=2"))
                .andExpect(status().isOk());

        Mockito.verify(tourService).searchAndFilterTours(any(), any(),
                eq(java.time.LocalDate.of(2027, 1, 10)), eq(java.time.LocalDate.of(2027, 1, 15)), eq(2),
                any(), any(), any(), any(), any(), anyInt(), anyInt(), any(), any());
    }

    @Test
    void getDepartures_ShouldSendDatesTheBrowserCanRead() throws Exception {
        java.time.LocalDate departure = java.time.LocalDate.of(2027, 1, 10);
        Mockito.when(departureService.getOpenDepartures(1L)).thenReturn(List.of(
                new myproject.booking_tour.dto.response.DepartureResponse(5L, departure, departure.plusDays(2), 20, 15, "OPEN", true)));

        mockMvc.perform(get("/api/tours/1/departures"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].departureDate").value("2027-01-10"))
                .andExpect(jsonPath("$.data[0].returnDate").value("2027-01-12"))
                .andExpect(jsonPath("$.data[0].bookable").value(true));
    }

    @Test
    void changeTourStatus_ShouldReturn200() throws Exception {
        Mockito.when(tourService.changeStatus(1L, "INACTIVE")).thenReturn(new TourResponse());

        mockMvc.perform(put("/api/tours/1/status")
                .param("status", "INACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}

