package com.eventsphere;

import com.eventsphere.repository.UniversityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class PublicDiscoveryTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UniversityRepository universities;

    @Test
    void universityDirectoryListsCatalogueAndFiltersByState() throws Exception {
        mockMvc.perform(get("/universities"))
                .andExpect(status().isOk())
                .andExpect(view().name("universities"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Visvesvaraya Technological University")));
        mockMvc.perform(get("/universities").param("state", "Karnataka"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("universities"));
    }

    @Test
    void universityProfilePageLoads() throws Exception {
        var vtu = universities.findByCode("VTU").orElseThrow();
        mockMvc.perform(get("/universities/" + vtu.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("university-profile"))
                .andExpect(model().attributeExists("university"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Visvesvaraya Technological University")));
    }

    @Test
    void institutionDirectoryFiltersAndPagination() throws Exception {
        mockMvc.perform(get("/institutions"))
                .andExpect(status().isOk())
                .andExpect(view().name("institutions"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BGS College of Engineering and Technology")));
        mockMvc.perform(get("/institutions").param("state", "Karnataka").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("totalPages"));
    }

    @Test
    void leaderboardIsPublic() throws Exception {
        mockMvc.perform(get("/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("leaderboard"))
                .andExpect(model().attributeExists("topStudents"))
                .andExpect(model().attributeExists("topColleges"))
                .andExpect(model().attributeExists("topUniversities"));
    }

    @Test
    void eventDiscoveryFiltersByCategoryAndUniversity() throws Exception {
        mockMvc.perform(get("/events").param("category", "Technical"))
                .andExpect(status().isOk())
                .andExpect(view().name("events"))
                .andExpect(model().attributeExists("registeredCounts"))
                .andExpect(model().attributeExists("categories"));
        mockMvc.perform(get("/events").param("university", "Visvesvaraya"))
                .andExpect(status().isOk())
                .andExpect(view().name("events"));
    }

    @Test
    void homepageExposesPlatformStatistics() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("institutionCount"))
                .andExpect(model().attributeExists("universityCount"))
                .andExpect(model().attributeExists("publicEventCount"))
                .andExpect(model().attributeExists("registrationCount"))
                .andExpect(model().attributeExists("categories"));
    }
}
