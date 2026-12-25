package com.patryk.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.patryk.dto.LaptopResponse;
import com.patryk.exception.ConflictException;
import com.patryk.exception.NotFoundException;
import com.patryk.model.LaptopCondition;
import com.patryk.service.LaptopService;

/** Test samej warstwy WWW: startują tylko kontroler i obsługa wyjątków, a serwis jest atrapą (mock). */
@WebMvcTest(LaptopController.class)
class LaptopControllerTest {

    private static final String VALID = """
            {"branchId":1,"model":"T480","brand":"Lenovo","condition":"WORKING",
             "year":2018,"price":1200.0,"ramGb":16,"batteryHealth":87}""";

    private static final LaptopResponse T480 =
            new LaptopResponse(7L, 1L, "T480", "Lenovo", LaptopCondition.WORKING, 2018, 1200, 16, 87);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LaptopService service;

    @Test
    void addReturns201WithLocation() throws Exception {
        when(service.add(any())).thenReturn(T480);
        mvc.perform(post("/api/laptop").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/laptop/7"))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.condition").value("WORKING"));
    }

    @ParameterizedTest
    @CsvSource({
            "'\"price\":1200.0', '\"price\":-1', price",
            "'\"price\":1200.0', '\"price\":null', price",
            "'\"year\":2018', '\"year\":1900', year",
            "'\"year\":2018', '\"year\":9999', yearNotInFuture",
            "'\"batteryHealth\":87', '\"batteryHealth\":101', batteryHealth",
            "'\"ramGb\":16', '\"ramGb\":0', ramGb",
            "'\"model\":\"T480\"', '\"model\":\"  \"', model",
            "'\"branchId\":1,', '', branchId"
    })
    void addRejectsInvalidField(String valid, String invalid, String field) throws Exception {
        mvc.perform(post("/api/laptop").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace(valid, invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors." + field).exists());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{zepsuty", "[]", "{\"condition\":\"NOWY\"}", "{\"year\":\"abc\"}"})
    void addRejectsUnreadableBody(String body) throws Exception {
        mvc.perform(post("/api/laptop").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void addToFullBranchReturns409() throws Exception {
        when(service.add(any())).thenThrow(new ConflictException("Oddział jest pełny."));
        mvc.perform(post("/api/laptop").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Oddział jest pełny."));
    }

    @Test
    void addToMissingBranchReturns404() throws Exception {
        when(service.add(any())).thenThrow(NotFoundException.branch(1L));
        mvc.perform(post("/api/laptop").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isNotFound());
    }

    @Test
    void getReturnsLaptop() throws Exception {
        when(service.get(7L)).thenReturn(T480);
        mvc.perform(get("/api/laptop/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value("T480"));
    }

    @Test
    void getMissingReturns404() throws Exception {
        when(service.get(99L)).thenThrow(NotFoundException.laptop(99L));
        mvc.perform(get("/api/laptop/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", containsString("99")));
    }

    @Test
    void getWithTextIdReturns400() throws Exception {
        mvc.perform(get("/api/laptop/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/laptop/7")).andExpect(status().isNoContent());
        verify(service).delete(7L);
    }

    @Test
    void deleteMissingReturns404() throws Exception {
        doThrow(NotFoundException.laptop(99L)).when(service).delete(99L);
        mvc.perform(delete("/api/laptop/99")).andExpect(status().isNotFound());
    }

    @Test
    void updateReturnsChangedLaptop() throws Exception {
        when(service.update(eq(7L), any())).thenReturn(T480);
        mvc.perform(put("/api/laptop/7").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void searchPassesFilters() throws Exception {
        when(service.search("Lenovo", LaptopCondition.WORKING)).thenReturn(List.of(T480));
        mvc.perform(get("/api/laptop?brand=Lenovo&condition=WORKING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/laptop?condition=NOWY")).andExpect(status().isBadRequest());
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        mvc.perform(patch("/api/laptop/7")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unexpectedErrorHidesDetails() throws Exception {
        when(service.get(7L)).thenThrow(new IllegalStateException("tajne szczegóły"));
        mvc.perform(get("/api/laptop/7"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Błąd serwera."));
    }
}
