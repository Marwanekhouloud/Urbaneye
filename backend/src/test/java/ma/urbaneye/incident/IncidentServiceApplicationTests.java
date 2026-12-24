package ma.urbaneye.incident;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
@AutoConfigureMockMvc
@Transactional
class IncidentServiceApplicationTests {
    private static final String INCIDENTS = "/api/incidents";
    private static final String REPORT = """
            {"title":"Trottoir","description":"Dalle cassée","latitude":33.5,"longitude":-7.6}
            """;
    private static final KeyPair KEYS = generateKeys();
    private static final String CITIZEN = bearer(10001, "CITIZEN", 101L);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    // Ne jamais publier les événements en attente du développeur pendant les tests.
    @MockitoBean TaskScheduler taskScheduler;

    @TestBean
    RSAPublicKey publicKey;

    static RSAPublicKey publicKey() {
        return (RSAPublicKey) KEYS.getPublic();
    }

    @Test
    void contextLoads() {
    }

    @Test
    void verifiesAccessTokensBeforeReadingIncidents() throws Exception {
        mvc.perform(get(INCIDENTS)).andExpect(status().isUnauthorized());
        mvc.perform(post(INCIDENTS).header("X-User-Id", "10001").contentType(APPLICATION_JSON).content(REPORT))
                .andExpect(status().isUnauthorized());
        var valid = claims(10001, "CITIZEN", null);
        for (String invalid : List.of(
                sign(valid, generateKeys()),
                sign(claims(10001, "CITIZEN", null).issuer("other"), KEYS),
                sign(claims(10001, "CITIZEN", null).audience(List.of("other")), KEYS),
                sign(claims(10001, "CITIZEN", null).expiresAt(Instant.now().minusSeconds(120)), KEYS),
                sign(claims(10001, "CITIZEN", null).subject("abc"), KEYS),
                bearer(10002, "AGENT", null))) {
            mvc.perform(get(INCIDENTS).header(AUTHORIZATION, invalid)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void limitsReportsAndHistoryToVerifiedOwners() throws Exception {
        long id = report(CITIZEN);
        String other = bearer(10002, "CITIZEN", 101L);
        report(other);
        jdbc.update("""
                INSERT INTO incident(title, description, latitude, longitude, author_id)
                VALUES ('Avant JWT', 'Ancien signalement', 33, -7, 10001)
                """);
        assertEquals(10001L, jdbc.queryForObject("SELECT author_id FROM incident WHERE id=?", Long.class, id));
        assertEquals("Dalle cassée", jdbc.queryForObject(
                "SELECT description FROM incident_outbox WHERE incident_id=?", String.class, id));
        mvc.perform(get(INCIDENTS).header(AUTHORIZATION, CITIZEN).param("status", "REPORTED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id));
        mvc.perform(get(INCIDENTS + "/{id}/history", id).header(AUTHORIZATION, CITIZEN))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].changedBy").value(10001));
        mvc.perform(get(INCIDENTS + "/{id}/history", id).header(AUTHORIZATION, other))
                .andExpect(status().isNotFound());
        mvc.perform(patch(INCIDENTS + "/{id}/status", id).header(AUTHORIZATION, CITIZEN)
                        .contentType(APPLICATION_JSON).content("{\"status\":\"ASSIGNED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void validatesCoordinatesAndAllowsCitizensWithoutACity() throws Exception {
        for (String invalid : List.of(REPORT.replace("33.5", "null"), REPORT.replace("-7.6", "181"))) {
            mvc.perform(post(INCIDENTS).header(AUTHORIZATION, CITIZEN).contentType(APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest());
        }
        long id = report(bearer(10003, "CITIZEN", null));
        mvc.perform(get(INCIDENTS + "/{id}/history", id).header(AUTHORIZATION, bearer(10004, "CITY_ADMIN", 101L)))
                .andExpect(status().isNotFound());
        mvc.perform(get(INCIDENTS + "/{id}/history", id).header(AUTHORIZATION, bearer(10005, "SUPER_ADMIN", null)))
                .andExpect(status().isOk());
    }

    @Test
    void limitsMunicipalActionsToTheCityAndRequiresAssignment() throws Exception {
        long id = report(CITIZEN);
        String admin = bearer(10004, "CITY_ADMIN", 101L);
        String agent = bearer(10006, "AGENT", 101L);
        String otherAdmin = bearer(10007, "CITY_ADMIN", 102L);
        String assign = INCIDENTS + "/{id}/assign";
        String statusPath = INCIDENTS + "/{id}/status";
        Long service = jdbc.queryForObject("SELECT min(id) FROM municipal_service", Long.class);
        String assignment = "{\"municipalServiceId\":" + service + "}";

        mvc.perform(get(INCIDENTS).header(AUTHORIZATION, otherAdmin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(0));
        mvc.perform(patch(assign, id).header(AUTHORIZATION, otherAdmin).contentType(APPLICATION_JSON).content(assignment))
                .andExpect(status().isNotFound());
        mvc.perform(patch(assign, id).header(AUTHORIZATION, agent).contentType(APPLICATION_JSON).content(assignment))
                .andExpect(status().isForbidden());
        mvc.perform(patch(statusPath, id).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content("{\"status\":\"ASSIGNED\"}"))
                .andExpect(status().isConflict());
        mvc.perform(patch(assign, id).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(assignment))
                .andExpect(status().isOk()).andExpect(jsonPath("$.municipalServiceId").value(service))
                .andExpect(jsonPath("$.status").value("ASSIGNED")).andExpect(jsonPath("$.cityId").value(101));
        entityManager.flush();
        entityManager.clear();
        for (String next : List.of("IN_PROGRESS", "RESOLVED")) {
            mvc.perform(patch(statusPath, id).header(AUTHORIZATION, agent).contentType(APPLICATION_JSON)
                            .content("{\"status\":\"" + next + "\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(next));
        }
        assertEquals(List.of(10001L, 10004L, 10006L, 10006L), jdbc.queryForList(
                "SELECT changed_by FROM status_history WHERE incident_id=? ORDER BY id", Long.class, id));
    }

    private long report(String bearer) throws Exception {
        var response = mvc.perform(post(INCIDENTS).header(AUTHORIZATION, bearer).header("X-User-Id", "999")
                        .contentType(APPLICATION_JSON).content(REPORT))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("REPORTED"))
                .andExpect(jsonPath("$.severity").value(nullValue())).andReturn().getResponse();
        return new ObjectMapper().readTree(response.getContentAsByteArray()).get("id").asLong();
    }

    private static KeyPair generateKeys() {
        try {
            return KeyPairGenerator.getInstance("RSA").generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String bearer(long id, String role, Long cityId) {
        return sign(claims(id, role, cityId), KEYS);
    }

    private static JwtClaimsSet.Builder claims(long id, String role, Long cityId) {
        var claims = JwtClaimsSet.builder().issuer("urbaneye-identity").audience(List.of("urbaneye-api"))
                .subject(Long.toString(id)).claim("roles", List.of(role))
                .issuedAt(Instant.now().minusSeconds(300)).expiresAt(Instant.now().plusSeconds(900));
        return cityId == null ? claims : claims.claim("city_id", cityId);
    }

    private static String sign(JwtClaimsSet.Builder claims, KeyPair keys) {
        var encoder = NimbusJwtEncoder.withKeyPair((RSAPublicKey) keys.getPublic(),
                (RSAPrivateKey) keys.getPrivate()).build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}
