package ma.urbaneye.ai;

import ma.urbaneye.ai.consumer.IncidentConsumer;
import ma.urbaneye.ai.domain.*;
import ma.urbaneye.ai.dto.IncidentEvent;
import ma.urbaneye.ai.event.AnalysisResultEvent;
import ma.urbaneye.ai.messaging.*;
import ma.urbaneye.ai.publisher.AnalysisResultPublisher;
import ma.urbaneye.ai.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static ma.urbaneye.ai.config.RabbitMQConfig.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnalysisTests {
    private final ObjectMapper mapper = new ObjectMapper();
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final ConfirmedSender sender = new ConfirmedSender(rabbit, 50);
    private final MockIncidentAnalyzer analyzer = new MockIncidentAnalyzer();
    private final List<Message> sent = new ArrayList<>();

    private IncidentConsumer consumer(IncidentAnalyzer strategy) {
        var handler = new DeliveryHandler(sender, mock(RabbitListenerEndpointRegistry.class), 3, 1, 3);
        return new IncidentConsumer(handler, new IncidentAnalysisService(strategy,
                new AnalysisResultPublisher(sender, mapper), "mock"));
    }

    private Message input(String json) {
        Message message = new Message(json.getBytes(StandardCharsets.UTF_8));
        message.getMessageProperties().setReceivedRoutingKey(ROUTING_KEY);
        return message;
    }

    private void broker(String outcome) {
        doAnswer(call -> {
            Message message = call.getArgument(2);
            sent.add(message);
            CorrelationData data = call.getArgument(3);
            if (outcome.equals("UNROUTABLE")) {
                data.setReturned(new ReturnedMessage(message, 312, "NO_ROUTE", EXCHANGE, RESULT_KEY));
            }
            if (!outcome.equals("CONFIRM_TIMEOUT")) {
                data.getFuture().complete(new CorrelationData.Confirm(!outcome.equals("NACK"), null));
            }
            return null;
        }).when(rabbit).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));
    }

    @ParameterizedTest
    @CsvSource({
            "Grand nid-de-poule sur la route,ROAD_DAMAGE,4,Voirie",
            "LAMPADAIRE    en panne,PUBLIC_LIGHTING,2,Éclairage public",
            "Accumulation de déchets,WASTE,2,Propreté",
            "Fuite d’eau dans la rue,WATER_LEAK,3,Eau et assainissement",
            "Égout bouché,SEWAGE,3,Eau et assainissement",
            "Arbre tombé,GREEN_SPACES,3,Espaces verts",
            "Incendie dans un bâtiment,FIRE,5,"
    })
    void classify(String description, IncidentCategory expected, short severity, String service) {
        var result = analyzer.analyze(new IncidentEvent(7L, description, null));
        assertEquals(expected, result.category());
        assertEquals(severity, result.severity());
        assertEquals(service, result.recommendedServiceName());
        assertEquals(service == null ? AnalysisStatus.NEEDS_REVIEW : AnalysisStatus.DONE, result.status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Inconnu", "Arbre et lampadaire"})
    void review(String description) {
        var result = analyzer.analyze(new IncidentEvent(2L, description, null));
        assertEquals(AnalysisStatus.NEEDS_REVIEW, result.status());
        assertNull(result.severity());
    }

    @Test
    void validatesClassification() {
        for (Short severity : new Short[]{0, 6, null}) {
            assertThrows(IllegalArgumentException.class, () -> new AnalysisResult(
                    IncidentCategory.WASTE, severity, "Propreté", "test", AnalysisStatus.DONE));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "null", "{\"description\":\"x\"}", "{\"incidentId\":7}",
            "{\"incidentId\":0,\"description\":\"x\"}", "{\"incidentId\":7,\"description\":\"  \"}"})
    void invalidGoesDirectlyToDlq(String json) {
        broker("ACK");
        consumer(analyzer).receiveIncident(input(json));
        verify(rabbit).send(eq(DLX), eq(AI_DLQ), any(Message.class), any(CorrelationData.class));
        assertEquals(1, sent.size());
        assertEquals(1, sent.getFirst().getMessageProperties().getHeaders().get("x-attempts"));
    }

    @Test
    void duplicateAndContract() throws Exception {
        broker("ACK");
        var listener = consumer(analyzer);
        var message = input("{\"incidentId\":7,\"description\":\"Grand nid de poule\"}");
        listener.receiveIncident(message);
        message.getMessageProperties().setMessageId("incident.created:7");
        listener.receiveIncident(message);
        assertEquals(2, sent.size());
        var first = mapper.readValue(sent.getFirst().getBody(), AnalysisResultEvent.class);
        assertEquals(first.eventId(), mapper.readValue(sent.getLast().getBody(), AnalysisResultEvent.class).eventId());
        assertEquals("incident.created:7", first.analysisId());
        assertEquals(MessageDeliveryMode.PERSISTENT, sent.getFirst().getMessageProperties().getDeliveryMode());
        var fixture = mapper.readTree(getClass().getResourceAsStream("/result-v1.json"));
        var expected = mapper.treeToValue(fixture, AnalysisResultEvent.class);
        assertEquals(fixture, mapper.readTree(mapper.writeValueAsBytes(expected)));
        assertEquals(expected.category(), first.category());
        assertEquals(expected.analysisStatus(), first.analysisStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"NACK", "UNROUTABLE", "CONFIRM_TIMEOUT"})
    void publicationFailurePropagates(String reason) {
        broker(reason);
        var publisher = new AnalysisResultPublisher(sender, mapper);
        var result = mapper.readValue(getClass().getResourceAsStream("/result-v1.json"), AnalysisResultEvent.class);
        assertEquals(reason, assertThrows(AmqpException.class, () -> publisher.publish(result)).getMessage());
    }

    @Test
    void failedAnalyzerReportsFailureAndQuarantinesOriginal() {
        broker("ACK");
        IncidentAnalyzer broken = mock(IncidentAnalyzer.class);
        when(broken.analyze(any())).thenThrow(new IllegalStateException());
        consumer(broken).receiveIncident(input("{\"incidentId\":7,\"description\":\"route\"}"));
        verify(broken, times(4)).analyze(any());
        assertEquals(AnalysisStatus.FAILED, mapper.readValue(sent.getFirst().getBody(),
                AnalysisResultEvent.class).analysisStatus());
        assertEquals(2, sent.size());
        verify(rabbit).send(eq(DLX), eq(AI_DLQ), any(Message.class), any(CorrelationData.class));
    }
}
