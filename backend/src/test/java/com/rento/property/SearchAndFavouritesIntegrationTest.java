package com.rento.property;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.favourite.FavouriteRepository;
import com.rento.user.UserRepository;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "rento.jwt.secret=search-integration-test-secret-key-32-bytes",
        "rento.admin-seed.name=Rento Admin",
        "rento.admin-seed.email=admin@rento.test",
        "rento.admin-seed.password=AdminPass123"
})
class SearchAndFavouritesIntegrationTest {

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("rento")
            .withUsername("rento")
            .withPassword("rento_test");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private FavouriteRepository favouriteRepository;

    @Autowired
    private PropertyRepository propertyRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void cleanup() {
        favouriteRepository.deleteAll();
        propertyRepository.deleteAll();
        userRepository.findAll().stream()
                .filter(user -> !"admin@rento.test".equalsIgnoreCase(user.getEmail()))
                .forEach(userRepository::delete);
    }

    @Test
    void searchIndexesExistInMySql() {
        List<String> indexes = jdbcTemplate.queryForList(
                "SELECT DISTINCT INDEX_NAME FROM INFORMATION_SCHEMA.STATISTICS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'properties'",
                String.class);
        assertThat(indexes).contains(
                "idx_properties_search",
                "idx_properties_status_rent",
                "idx_properties_status_created");
    }

    @Test
    void combinedFiltersSortingPaginationAndEmptyResultsWork() throws Exception {
        Cookie owner = registerAndGetCookie("Search Owner", "searchowner@example.com", "OWNER");
        Cookie admin = loginAndGetCookie("admin@rento.test", "AdminPass123");

        long p1 = createAndPublish(owner, admin, "Chennai Apt Low", "Chennai", "APARTMENT", 2, "18000.00");
        createAndPublish(owner, admin, "Chennai Apt High", "Chennai", "APARTMENT", 2, "32000.00");
        createAndPublish(owner, admin, "Chennai Villa", "Chennai", "VILLA", 4, "70000.00");
        createAndPublish(owner, admin, "Bengaluru Studio", "Bengaluru", "STUDIO", 1, "20000.00");
        // Unpublished DRAFT listing must never appear in public search
        createDraft(owner, "Hidden Chennai Apt", "Chennai", "APARTMENT", 2, "19000.00");

        // Combined filter + rent ascending sort
        mockMvc.perform(get("/api/v1/properties")
                        .param("city", "chennai")
                        .param("type", "APARTMENT")
                        .param("bedrooms", "2")
                        .param("minRent", "15000")
                        .param("maxRent", "35000")
                        .param("sort", "monthlyRent,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].id").value(p1))
                .andExpect(jsonPath("$.items[0].title").value("Chennai Apt Low"))
                .andExpect(jsonPath("$.items[1].title").value("Chennai Apt High"));

        // Pagination
        mockMvc.perform(get("/api/v1/properties")
                        .param("sort", "monthlyRent,asc")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(2));

        // Empty results
        mockMvc.perform(get("/api/v1/properties")
                        .param("city", "NonexistentCity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.items").isEmpty());

        // Invalid rent range
        mockMvc.perform(get("/api/v1/properties")
                        .param("minRent", "50000")
                        .param("maxRent", "10000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILTER"));
    }

    @Test
    void favouritesEndpointsAreAuthenticatedIdempotentAndOnlyAllowPublishedListings() throws Exception {
        Cookie owner = registerAndGetCookie("Fav Owner", "favowner@example.com", "OWNER");
        Cookie tenant = registerAndGetCookie("Fav Tenant", "favtenant@example.com", "TENANT");
        Cookie admin = loginAndGetCookie("admin@rento.test", "AdminPass123");

        long publishedId = createAndPublish(owner, admin, "Saved Flat", "Coimbatore", "APARTMENT", 2, "16000.00");
        long draftId = createDraft(owner, "Draft Flat", "Coimbatore", "APARTMENT", 2, "15000.00");

        // Unauthenticated requests get 401
        mockMvc.perform(get("/api/v1/favourites"))
                .andExpect(status().isUnauthorized());

        // Cannot favourite unpublished listing -> 404
        mockMvc.perform(put("/api/v1/favourites/" + draftId).with(csrf()).cookie(tenant))
                .andExpect(status().isNotFound());

        // Idempotent PUT
        mockMvc.perform(put("/api/v1/favourites/" + publishedId).with(csrf()).cookie(tenant))
                .andExpect(status().isNoContent());
        mockMvc.perform(put("/api/v1/favourites/" + publishedId).with(csrf()).cookie(tenant))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/favourites").cookie(tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(publishedId));

        // Idempotent DELETE
        mockMvc.perform(delete("/api/v1/favourites/" + publishedId).with(csrf()).cookie(tenant))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/favourites/" + publishedId).with(csrf()).cookie(tenant))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/favourites").cookie(tenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private long createDraft(
            Cookie owner, String title, String city, String type, int bedrooms, String rent) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "title", title,
                "description", "Clean well-lit home close to transit.",
                "city", city,
                "address", "12 Main Road",
                "type", type,
                "bedrooms", bedrooms,
                "monthlyRent", rent,
                "deposit", "30000.00"
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/properties")
                        .with(csrf())
                        .cookie(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createAndPublish(
            Cookie owner, Cookie admin, String title, String city, String type, int bedrooms, String rent)
            throws Exception {
        long id = createDraft(owner, title, city, type, bedrooms, rent);
        mockMvc.perform(post("/api/v1/properties/" + id + "/submit").with(csrf()).cookie(owner))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/properties/" + id + "/decision")
                        .with(csrf())
                        .cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("decision", "APPROVE"))))
                .andExpect(status().isOk());
        return id;
    }

    private Cookie registerAndGetCookie(String name, String email, String role) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", name,
                "email", email,
                "password", "StrongPass1",
                "role", role
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return result.getResponse().getCookie("rento_auth");
    }

    private Cookie loginAndGetCookie(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "email", email,
                "password", password
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie("rento_auth");
    }
}
