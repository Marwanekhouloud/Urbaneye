package ma.urbaneye.incident;

import jakarta.persistence.EntityManager;
import ma.urbaneye.incident.event.AnalysisResultEvent;
import ma.urbaneye.incident.incident.*;
import ma.urbaneye.incident.municipalservice.MunicipalServiceRepository;
import ma.urbaneye.incident.messaging.ConfirmedSender;
import ma.urbaneye.incident.messaging.DeliveryHandler;
import ma.urbaneye.incident.messaging.IncidentAnalysisConsumer;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.support.converter.MessageConverter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.UUID;

import static ma.urbaneye.incident.incident.IncidentAnalysisService.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static ma.urbaneye.incident.config.RabbitMQConfig.*;

@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
@Transactional
class AnalysisIntegrationTests {
    @MockitoBean TaskScheduler scheduler;
    @TestBean RSAPublicKey publicKey;
    static RSAPublicKey publicKey() {
        return IncidentServiceApplicationTests.publicKey();
    }

    @Autowired IncidentAnalysisService analysis;
    @Autowired IncidentRepository incidents;
    @Autowired MunicipalServiceRepository services;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired ObjectMapper mapper;
    @Autowired TransactionTemplate tx;
    @Autowired MessageConverter converter;

    @ParameterizedTest
    @ValueSource(strings = {"{", "null", "{\"category\":\"BAD\"}", "{\"category\":1}",
            "{\"severity\":2.5}", "{\"eventVersion\":2}"})
    void rawMessageReachesQuarantineWithoutConversion(String json) {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setReceivedRoutingKey(RESULT_KEY);
        var message = new Message(json.getBytes(java.nio.charset.StandardCharsets.UTF_8), properties);
        assertArrayEquals(message.getBody(), (byte[]) converter.fromMessage(message));
        var sender = mock(ConfirmedSender.class);
        var handler = new DeliveryHandler(sender, mock(RabbitListenerEndpointRegistry.class), 3, 1, 3);
        new IncidentAnalysisConsumer(handler, analysis).receive(message);
        verify(sender).send(eq(DLX), eq(RESULT_DLQ), argThat(dead ->
                java.util.Arrays.equals(message.getBody(), dead.getBody())
                        && Integer.valueOf(1).equals(dead.getMessageProperties().getHeaders().get("x-attempts"))));
    }

    private Incident create() {
        return incidents.saveAndFlush(new Incident("Test", "Trou", 33d, -7d, null, 1L, 1L));
    }

    private AnalysisResultEvent result(long id, String service, int severity) {
        return new AnalysisResultEvent(UUID.randomUUID(), 1, id, "incident.created:" + id,
                IncidentCategory.ROAD_DAMAGE, (short) severity, service, "Test", AnalysisStatus.DONE,
                Instant.now(), "MOCK");
    }

    private int markers(long id) {
        return jdbc.queryForObject("SELECT count(*) FROM analysis_inbox WHERE incident_id=?", Integer.class, id);
    }

    @Test
    void contract() {
        var tree = mapper.readTree(getClass().getResourceAsStream("/result-v1.json"));
        var event = mapper.treeToValue(tree, AnalysisResultEvent.class);
        assertEquals(Instant.parse("2026-12-20T15:30:00Z"), event.analyzedAt());
        assertEquals(tree, mapper.readTree(mapper.writeValueAsBytes(event)));
    }

    @Test
    void persistsAndSerializesOnce() {
        var incident = create();
        long id = incident.getId();
        var before = mapper.valueToTree(IncidentResponse.from(incident));
        assertTrue(before.path("severity").isNull());
        assertEquals("PENDING", before.path("analysisStatus").asString());
        var event = result(id, "Voirie", 4);
        assertEquals(APPLIED, analysis.apply(event));
        em.flush();
        em.clear();
        assertEquals(DUPLICATE, analysis.apply(event));
        assertEquals(DUPLICATE, analysis.apply(result(id, "Propreté", 2)));
        assertEquals(1, markers(id));
        var after = mapper.valueToTree(IncidentResponse.from(incidents.findById(id).orElseThrow()));
        assertEquals("DONE", after.path("analysisStatus").asString());
        assertEquals("ROAD_DAMAGE", after.path("category").asString());
        assertEquals("Voirie", after.path("recommendedMunicipalService").asString());
        assertEquals(4, after.path("severity").asInt());
        assertEquals("REPORTED", after.path("status").asString());
        assertTrue(after.path("municipalServiceId").isNull());
    }

    @ParameterizedTest
    @EnumSource(value = AnalysisStatus.class, names = {"FAILED", "NEEDS_REVIEW"})
    void nullableTerminalResult(AnalysisStatus status) {
        long id = create().getId();
        analysis.apply(new AnalysisResultEvent(UUID.randomUUID(), 1, id, "incident.created:" + id,
                null, null, null, "Test", status, Instant.now(), "MOCK"));
        em.flush();
        em.clear();
        assertEquals(status, incidents.findById(id).orElseThrow().getAnalysisStatus());
    }

    @Test
    void unknownRecommendation() {
        var incident = create();
        analysis.apply(result(incident.getId(), "Missing", 3));
        assertNull(incident.getRecommendedServiceName());
        assertEquals(AnalysisStatus.NEEDS_REVIEW, incident.getAnalysisStatus());
    }

    @Test
    void invalidSeverity() {
        var incident = create();
        assertThrows(IllegalArgumentException.class, () -> analysis.apply(result(incident.getId(), "Voirie", 6)));
        assertEquals(0, markers(incident.getId()));
    }

    @Test
    void missingIncident() {
        assertThrows(IllegalArgumentException.class, () -> analysis.apply(result(Long.MAX_VALUE, "Voirie", 3)));
    }

    @Test
    void staleRequestCannotWin() {
        var incident = create();
        assertEquals(STALE, analysis.apply(new AnalysisResultEvent(UUID.randomUUID(), 1, incident.getId(),
                "old:1", IncidentCategory.WASTE, (short) 1, "Propreté", "Test",
                AnalysisStatus.DONE, Instant.now(), "MOCK")));
        assertEquals(AnalysisStatus.PENDING, incident.getAnalysisStatus());
        assertEquals(0, markers(incident.getId()));
    }

    @ParameterizedTest
    @EnumSource(value = IncidentStatus.class, names = {"ASSIGNED", "IN_PROGRESS", "RESOLVED"})
    void preservesHumanDecision(IncidentStatus status) {
        var incident = create();
        var actual = services.findAll().stream().filter(s -> s.getName().equals("Propreté")).findFirst().orElseThrow();
        incident.assignedTo(actual);
        if (status != IncidentStatus.ASSIGNED) incident.changeStatus(IncidentStatus.IN_PROGRESS);
        if (status == IncidentStatus.RESOLVED) incident.changeStatus(status);
        analysis.apply(result(incident.getId(), "Voirie", 4));
        em.flush();
        em.clear();
        var persisted = incidents.findById(incident.getId()).orElseThrow();
        assertEquals(status, persisted.getStatus());
        assertEquals(actual.getId(), persisted.getMunicipalService().getId());
        assertEquals("Voirie", persisted.getRecommendedServiceName());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void competingWriteRollsBackMarkerAndAllowsRetry() {
        long id = create().getId();
        var event = result(id, "Voirie", 4);
        try {
            var other = new TransactionTemplate(tx.getTransactionManager());
            other.setPropagationBehavior(Propagation.REQUIRES_NEW.value());
            assertThrows(OptimisticLockingFailureException.class, () -> tx.executeWithoutResult(status -> {
                incidents.findById(id).orElseThrow();
                other.executeWithoutResult(s -> jdbc.update(
                        "UPDATE incident SET title='Changed', version=version+1 WHERE id=?", id));
                analysis.apply(event);
            }));
            assertEquals(0, markers(id));
            assertEquals(APPLIED, analysis.apply(event));
            assertEquals(1, markers(id));
            assertEquals("Changed", incidents.findById(id).orElseThrow().getTitle());
        } finally {
            jdbc.update("DELETE FROM analysis_inbox WHERE incident_id=?", id);
            incidents.deleteById(id);
        }
    }
}
