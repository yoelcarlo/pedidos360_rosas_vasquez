package cl.duoc.pedidos360.backend.consumer.kinesis;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import cl.duoc.pedidos360.backend.config.KinesisProperties;
import cl.duoc.pedidos360.backend.dto.DeadLetterEventoDto;
import cl.duoc.pedidos360.backend.publisher.KinesisEventPublisher;

/**
 * Centraliza la resiliencia del consumo:
 * 1. Tolerancia a duplicados (idempotencia por consumerGroup + eventId).
 * 2. Diferenciación entre errores irrecuperables (IllegalArgumentException) y transitorios.
 * 3. Reintentos con espera creciente (exponential backoff).
 * 4. Envío al Dead Letter Stream (DLS) sin detener el consumo del shard.
 */
@Component
public class KinesisErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(KinesisErrorHandler.class);

    private final Set<String> eventosProcesados = ConcurrentHashMap.newKeySet();
    private final KinesisEventPublisher publisher;
    private final KinesisProperties properties;

    public KinesisErrorHandler(KinesisEventPublisher publisher, KinesisProperties properties) {
        this.publisher = publisher;
        this.properties = properties;
    }

    public <T> void ejecutarConResiliencia(String consumerGroup, String streamOrigen, String eventId,
                                           String correlationId, String rawPayload, T evento, Consumer<T> accion) {
        String claveIdempotencia = consumerGroup + "::" + eventId;

        // 1. Control de idempotencia (tolerancia a duplicados)
        if (eventId != null && !eventosProcesados.add(claveIdempotencia)) {
            log.warn("[KINESIS-IDEMPOTENCIA] Evento duplicado ignorado | app={} | eventId={} | correlationId={}",
                    consumerGroup, eventId, correlationId);
            return;
        }

        int maxIntentos = Math.max(1, properties.getMaxRetries());
        long backoffMs = Math.max(200, properties.getRetryBackoffMs());

        for (int intento = 1; intento <= maxIntentos; intento++) {
            try {
                accion.accept(evento);
                return; // Éxito
            } catch (IllegalArgumentException e) {
                // Error de validación / negocio -> Irrecuperable: va directo al DLS sin reintentar
                log.error("[KINESIS-ERROR-IRRECUPERABLE] app={} | eventId={} | correlationId={} | intento={} | causa={}",
                        consumerGroup, eventId, correlationId, intento, e.getMessage());
                enviarADls(eventId, correlationId, streamOrigen, rawPayload, e.getMessage(), intento);
                return;
            } catch (Exception e) {
                // Error transitorio -> Reintentar con espera creciente
                log.warn("[KINESIS-ERROR-TRANSITORIO] app={} | eventId={} | correlationId={} | intento={}/{} | causa={}",
                        consumerGroup, eventId, correlationId, intento, maxIntentos, e.getMessage());

                if (intento == maxIntentos) {
                    log.error("[KINESIS-MAX-REINTENTOS] Agotados reintentos, enviando a DLS | app={} | eventId={} | correlationId={}",
                            consumerGroup, eventId, correlationId);
                    enviarADls(eventId, correlationId, streamOrigen, rawPayload,
                            "Agotados reintentos: " + e.getMessage(), intento);
                    return;
                }

                try {
                    long espera = backoffMs * (long) Math.pow(2, intento - 1);
                    Thread.sleep(espera);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    public void enviarErrorDeserializacionADls(String consumerGroup, String streamOrigen, String rawPayload, String causa) {
        log.error("[KINESIS-DESERIALIZACION] Payload corrupto | app={} | stream={} | causa={}",
                consumerGroup, streamOrigen, causa);
        enviarADls("corrupto-" + System.currentTimeMillis(), "sin-correlation", streamOrigen, rawPayload,
                "Error de deserialización JSON: " + causa, 1);
    }

    private void enviarADls(String eventId, String correlationId, String streamOrigen,
                            String rawPayload, String causa, int intentos) {
        DeadLetterEventoDto dls = new DeadLetterEventoDto(
                eventId, correlationId, streamOrigen, rawPayload, causa, intentos
        );
        publisher.publicarEnDeadLetter(dls);
    }
}