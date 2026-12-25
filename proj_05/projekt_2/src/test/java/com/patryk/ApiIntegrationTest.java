package com.patryk;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.patryk.model.Branch;
import com.patryk.repository.BranchRepository;
import com.patryk.repository.LaptopRepository;
import com.patryk.repository.RatingRepository;

/** Cała aplikacja od kontrolera po bazę H2 w pamięci. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:test")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private BranchRepository branches;
    @Autowired
    private LaptopRepository laptops;
    @Autowired
    private RatingRepository ratings;

    private long small;
    private long big;

    @BeforeEach
    void cleanDatabase() {
        ratings.deleteAll();
        laptops.deleteAll();
        branches.deleteAll();
        small = branches.save(new Branch("Gdańsk", 1)).getId();
        big = branches.save(new Branch("Kraków, centrum", 3)).getId();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String laptop(long branchId, String model) {
        return """
                {"branchId":%d,"model":"%s","brand":"Dell","condition":"WORKING",
                 "year":2020,"price":999.5,"ramGb":8,"batteryHealth":90}""".formatted(branchId, model);
    }

    private long idOf(String model) {
        return laptops.findAll().stream().filter(l -> l.getModel().equals(model)).findFirst().orElseThrow().getId();
    }

    @Test
    void fullAndDuplicatedLaptopsAreRejected() throws Exception {
        send(post("/api/laptop"), laptop(small, "A")).andExpect(status().isCreated());
        send(post("/api/laptop"), laptop(small, "B")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("pełny")));
        send(post("/api/laptop"), laptop(big, "A")).andExpect(status().isCreated());
        send(post("/api/laptop"), laptop(big, "A")).andExpect(status().isConflict());
        send(post("/api/laptop"), laptop(12345, "A")).andExpect(status().isNotFound());
    }

    @Test
    void updateChangesDataAndMovesBetweenBranches() throws Exception {
        send(post("/api/laptop"), laptop(small, "A"));
        send(post("/api/laptop"), laptop(big, "B"));

        // zapis bez zmian: laptop nie jest duplikatem samego siebie, a pełny oddział nie przeszkadza
        send(put("/api/laptop/" + idOf("A")), laptop(small, "A")).andExpect(status().isOk());
        send(put("/api/laptop/" + idOf("B")), laptop(small, "B")).andExpect(status().isConflict());
        send(put("/api/laptop/" + idOf("A")), laptop(big, "C")).andExpect(status().isOk());

        mvc.perform(get("/api/laptop/" + idOf("C")))
                .andExpect(jsonPath("$.branchId").value(big));
        mvc.perform(get("/api/branch/" + small + "/laptop")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void fillAndSummary() throws Exception {
        send(post("/api/laptop"), laptop(big, "A"));
        mvc.perform(get("/api/branch/" + big + "/fill"))
                .andExpect(jsonPath("$.laptopCount").value(1))
                .andExpect(jsonPath("$.fillPercent").value(33.33));

        send(post("/api/rating"), "{\"branchId\":" + big + ",\"score\":5}").andExpect(status().isCreated());
        send(post("/api/rating"), "{\"branchId\":" + big + ",\"score\":0}").andExpect(status().isCreated());
        mvc.perform(get("/api/storemanager"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].averageRating").isEmpty())
                .andExpect(jsonPath("$[1].averageRating").value(2.5));
    }

    @Test
    void csvEscapesValuesAndIncludesEmptyBranches() throws Exception {
        send(post("/api/laptop"), laptop(big, "A"));
        mvc.perform(get("/api/branch/" + big + "/csv")).andExpect(content().string(
                "oddzial,pojemnosc,model,marka,stan,rok,cena,ram_gb,bateria_procent\r\n"
                        + "\"Kraków, centrum\",3,A,Dell,WORKING,2020,999.5,8,90\r\n"));
        mvc.perform(get("/api/branch/csv")).andExpect(content().string(containsString("Gdańsk,1,,,,,,,\r\n")));
        mvc.perform(get("/api/branch/12345/csv")).andExpect(status().isNotFound());
    }

    @Test
    void onlyEmptyBranchCanBeDeleted() throws Exception {
        send(post("/api/laptop"), laptop(small, "A"));
        send(post("/api/rating"), "{\"branchId\":" + small + ",\"score\":4}");
        mvc.perform(delete("/api/branch/" + small)).andExpect(status().isConflict());

        mvc.perform(delete("/api/laptop/" + idOf("A"))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/branch/" + small)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/branch/" + small)).andExpect(status().isNotFound());
    }

    @Test
    void searchFiltersAreOptional() throws Exception {
        send(post("/api/laptop"), laptop(big, "A"));
        mvc.perform(get("/api/laptop")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/laptop?brand=dell&condition=WORKING")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/laptop?condition=DAMAGED")).andExpect(jsonPath("$.length()").value(0));
    }
}
