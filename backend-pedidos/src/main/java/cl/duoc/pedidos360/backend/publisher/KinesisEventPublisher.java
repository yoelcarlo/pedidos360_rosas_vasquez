package cl.duoc.pedidos360.backend.publisher;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import cl.duoc.pedidos360.backend.config.KinesisProperties;
import cl.duoc.pedidos360.backend.dto.AnaliticaEventoDto;
import cl.duoc.pedidos360.backend.dto.DeadLetterEventoDto;
import cl.duoc.pedidos360.backend.dto.PedidoEventoDto;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.model.PutRecordRequest;
import software.amazon.awssdk.services.kinesis.model.PutRecordResponse;
import software.amazon.awssdk.services.kinesis.model.PutRecordsRequest;
import software.amazon.awssdk.services.kinesis.model.PutRecordsRequestEntry;
import software.amazon.awssdk.services.kinesis.model.PutRecordsResponse;
import software.amazon.awssdk.services.kinesis.model.PutRecordsResultEntry;

/**
 * Productor centralizado para publicar eventos en los streams de Amazon Kinesis.
 * - Serializa DTOs tipados a JSON.
 * - Usa claves de partición justificadas por dominio.
 * - Verifica el resultado de envíos individuales y por lotes (detectando registros fallidos).
 */
@Component
public class KinesisEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KinesisEventPublisher.class);

    private final KinesisClient kinesisClient;
    private final KinesisProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public KinesisEventPublisher(KinesisClient kinesisClient, KinesisProperties properties) {
        this.kinesisClient = kinesisClient;
        this.properties = properties;
    }

    /**
     * Publica un evento de pedido usando pedidoId como Partition Key
     * para garantizar el orden de los eventos de un mismo pedido en un shard.
     */
    public PutRecordResponse publicarEventoPedido(PedidoEventoDto evento) {
        String streamName = properties.getStreams().getPedidos().getName();
        String partitionKey = evento.getPedidoId() != null
                ? "pedido-" + evento.getPedidoId()
                : evento.getEventId();
        return enviarRegistro(streamName, partitionKey, evento, evento.getEventId(), evento.getCorrelationId());
    }

    /**
     * Publica un evento de analítica usando cliente como Partition Key
     * para distribuir carga y agrupar métricas por cliente.
     */
    public PutRecordResponse publicarEventoAnalitica(AnaliticaEventoDto evento) {
        String streamName = properties.getStreams().getAnalitica().getName();
        String partitionKey = (evento.getCliente() != null && !evento.getCliente().isBlank())
                ? evento.getCliente()
                : evento.getEventId();
        return enviarRegistro(streamName, partitionKey, evento, evento.getEventId(), evento.getCorrelationId());
    }

    /**
     * Publica un lote de eventos de analítica y verifica explícitamente
     * si hubo registros fallidos en la respuesta de Kinesis (PutRecords).
     */
    public int publicarLoteAnalitica(List<AnaliticaEventoDto> eventos) {
        if (eventos == null || eventos.isEmpty()) {
            return 0;
        }
        String streamName = properties.getStreams().getAnalitica().getName();
        List<PutRecordsRequestEntry> entries = new ArrayList<>();

        for (AnaliticaEventoDto evento : eventos) {
            try {
                byte[] jsonBytes = objectMapper.writeValueAsString(evento).getBytes(StandardCharsets.UTF_8);
                String partitionKey = (evento.getCliente() != null && !evento.getCliente().isBlank())
                        ? evento.getCliente()
                        : evento.getEventId();

                entries.add(PutRecordsRequestEntry.builder()
                        .partitionKey(partitionKey)
                        .data(SdkBytes.fromByteArray(jsonBytes))
                        .build());
            } catch (Exception e) {
                log.error("[KINESIS-BATCH] Error serializando eventoId={}: {}", evento.getEventId(), e.getMessage());
            }
        }

        PutRecordsRequest request = PutRecordsRequest.builder()
                .streamName(streamName)
                .records(entries)
                .build();

        PutRecordsResponse response = kinesisClient.putRecords(request);
        int fallidos = response.failedRecordCount() != null ? response.failedRecordCount() : 0;

        if (fallidos > 0) {
            log.warn("[KINESIS-BATCH] Stream={} | Enviados={} | Fallidos={}", streamName, entries.size(), fallidos);
            List<PutRecordsResultEntry> resultados = response.records();
            for (int i = 0; i < resultados.size(); i++) {
                PutRecordsResultEntry res = resultados.get(i);
                if (res.errorCode() != null) {
                    log.error("[KINESIS-BATCH] Registro índice={} falló | errorCode={} | errorMsg={}",
                            i, res.errorCode(), res.errorMessage());
                }
            }
        } else {
            log.info("[KINESIS-BATCH] Lote enviado exitosamente a stream={} | total={}", streamName, entries.size());
        }
        return fallidos;
    }

    /**
     * Envía un evento irrecuperable al Dead Letter Stream (DLS) para auditoría o reproceso.
     */
    public void publicarEnDeadLetter(DeadLetterEventoDto dlsEvento) {
        String dlsStream = properties.getStreams().getDls().getName();
        String partitionKey = dlsEvento.getEventId() != null ? dlsEvento.getEventId() : "dls-sin-id";
        enviarRegistro(dlsStream, partitionKey, dlsEvento, dlsEvento.getEventId(), dlsEvento.getCorrelationId());
        log.warn("[KINESIS-DLS] Evento enviado al Dead Letter Stream={} | eventId={} | correlationId={} | causa={}",
                dlsStream, dlsEvento.getEventId(), dlsEvento.getCorrelationId(), dlsEvento.getCausaError());
    }

    private PutRecordResponse enviarRegistro(String streamName, String partitionKey, Object payload,
                                             String eventId, String correlationId) {
        try {
            byte[] jsonBytes = objectMapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);

            PutRecordRequest request = PutRecordRequest.builder()
                    .streamName(streamName)
                    .partitionKey(partitionKey)
                    .data(SdkBytes.fromByteArray(jsonBytes))
                    .build();

            PutRecordResponse response = kinesisClient.putRecord(request);

            log.info("[KINESIS-PRODUCER] Publicado en stream={} | shardId={} | sequenceNumber={} | eventId={} | correlationId={}",
                    streamName, response.shardId(), response.sequenceNumber(), eventId, correlationId);
            return response;
        } catch (Exception e) {
            log.error("[KINESIS-PRODUCER] Error publicando en stream={} | eventId={} | correlationId={} | causa={}",
                    streamName, eventId, correlationId, e.getMessage());
            throw new RuntimeException("Error al publicar evento en Kinesis: " + e.getMessage(), e);
        }
    }
}