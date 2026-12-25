package com.patryk.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.patryk.dto.BranchResponse;
import com.patryk.dto.FillResponse;
import com.patryk.dto.LaptopResponse;
import com.patryk.dto.RatingResponse;
import com.patryk.exception.ConflictException;
import com.patryk.exception.NotFoundException;
import com.patryk.model.LaptopCondition;
import com.patryk.service.BranchService;
import com.patryk.service.CsvService;
import com.patryk.service.LaptopService;
import com.patryk.service.RatingService;

@WebMvcTest({BranchController.class, StoreManagerController.class, RatingController.class})
class BranchControllerTest {

    private static final BranchResponse KRAKOW = new BranchResponse(1L, "Kraków", 10, 3L, 4.5);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private BranchService branchService;
    @MockitoBean
    private LaptopService laptopService;
    @MockitoBean
    private RatingService ratingService;
    @MockitoBean
    private CsvService csvService;

    @Test
    void storeManagerReturnsAllBranches() throws Exception {
        when(branchService.getAll()).thenReturn(List.of(KRAKOW));
        mvc.perform(get("/api/storemanager"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Kraków"))
                .andExpect(jsonPath("$[0].averageRating").value(4.5));
    }

    @Test
    void addBranchReturns201() throws Exception {
        when(branchService.add(any())).thenReturn(KRAKOW);
        mvc.perform(post("/api/branch").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kraków\",\"capacity\":10}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/branch/1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"\",\"capacity\":10}", "{\"capacity\":10}",
            "{\"name\":\"X\",\"capacity\":0}", "{\"name\":\"X\"}"})
    void addInvalidBranchReturns400(String body) throws Exception {
        mvc.perform(post("/api/branch").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isNotEmpty());
        verifyNoInteractions(branchService);
    }

    @Test
    void addExistingBranchReturns409() throws Exception {
        when(branchService.add(any())).thenThrow(new ConflictException("już istnieje"));
        mvc.perform(post("/api/branch").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kraków\",\"capacity\":10}"))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteBranch() throws Exception {
        mvc.perform(delete("/api/branch/1")).andExpect(status().isNoContent());
        verify(branchService).delete(1L);

        doThrow(NotFoundException.branch(99L)).when(branchService).delete(99L);
        mvc.perform(delete("/api/branch/99")).andExpect(status().isNotFound());

        doThrow(new ConflictException("nie jest pusty")).when(branchService).delete(2L);
        mvc.perform(delete("/api/branch/2")).andExpect(status().isConflict());
    }

    @Test
    void getBranch() throws Exception {
        when(branchService.get(1L)).thenReturn(KRAKOW);
        mvc.perform(get("/api/branch/1")).andExpect(status().isOk()).andExpect(jsonPath("$.capacity").value(10));
    }

    @Test
    void getLaptopsOfBranch() throws Exception {
        when(laptopService.getByBranch(1L)).thenReturn(List.of(
                new LaptopResponse(7L, 1L, "T480", "Lenovo", LaptopCondition.WORKING, 2018, 1200, 16, 87)));
        mvc.perform(get("/api/branch/1/laptop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].model").value("T480"));

        when(laptopService.getByBranch(99L)).thenThrow(NotFoundException.branch(99L));
        mvc.perform(get("/api/branch/99/laptop")).andExpect(status().isNotFound());
    }

    @Test
    void getFill() throws Exception {
        when(branchService.getFill(1L)).thenReturn(new FillResponse(1L, 3, 10, 30.0));
        mvc.perform(get("/api/branch/1/fill"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fillPercent").value(30.0));
    }

    @Test
    void csvIsReturnedAsFile() throws Exception {
        when(csvService.exportBranch(1L)).thenReturn("oddzial\r\nKraków\r\n");
        when(csvService.exportAll()).thenReturn("oddzial\r\nKraków\r\nGdańsk\r\n");
        mvc.perform(get("/api/branch/1/csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", containsString("oddzial_1.csv")))
                .andExpect(content().string(containsString("Kraków")));
        mvc.perform(get("/api/branch/csv"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Gdańsk")));
    }

    @Test
    void csvOfMissingBranchReturns404EvenWhenClientAcceptsOnlyCsv() throws Exception {
        when(csvService.exportBranch(99L)).thenThrow(NotFoundException.branch(99L));
        mvc.perform(get("/api/branch/99/csv").accept("text/csv")).andExpect(status().isNotFound());
    }

    @Test
    void addRatingReturns201() throws Exception {
        when(ratingService.add(any())).thenReturn(new RatingResponse(3L, 1L, 5, "ok", LocalDate.of(2026, 1, 2)));
        mvc.perform(post("/api/rating").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":1,\"score\":5,\"comment\":\"ok\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ratedOn").value("2026-01-02"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "6", "null", "4.7", "\"pięć\""})
    void addRatingOutsideScaleReturns400(String score) throws Exception {
        mvc.perform(post("/api/rating").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"branchId\":1,\"score\":" + score + "}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(ratingService);
    }

    @Test
    void getRatings() throws Exception {
        when(ratingService.getByBranch(1L)).thenReturn(List.of());
        mvc.perform(get("/api/branch/1/rating")).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void unknownAddressReturns404() throws Exception {
        mvc.perform(get("/api/nic")).andExpect(status().isNotFound());
    }
}
