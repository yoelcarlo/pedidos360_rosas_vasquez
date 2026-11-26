package cl.duoc.pedidos360.backend.dto;

import java.time.Instant;

/**
 * DTO para eventos irrecuperables enviados al Dead Letter Stream (DLS).
 * Guarda el payload original, el stream de origen, la causa del error y los intentos realizados.
 */
public class DeadLetterEventoDto {

    private String eventId;
    private String correlationId;
    private String streamOrigen;
    private String payloadOriginal;
    private String causaError;
    private int intentosRealizados;
    private String fechaFallo;

    public DeadLetterEventoDto() {
    }

    public DeadLetterEventoDto(String eventId, String correlationId, String streamOrigen,
                               String payloadOriginal, String causaError, int intentosRealizados) {
        this.eventId = eventId;
        this.correlationId = correlationId;
        this.streamOrigen = streamOrigen;
        this.payloadOriginal = payloadOriginal;
        this.causaError = causaError;
        this.intentosRealizados = intentosRealizados;
        this.fechaFallo = Instant.now().toString();
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public String getStreamOrigen() { return streamOrigen; }
    public void setStreamOrigen(String streamOrigen) { this.streamOrigen = streamOrigen; }
    public String getPayloadOriginal() { return payloadOriginal; }
    public void setPayloadOriginal(String payloadOriginal) { this.payloadOriginal = payloadOriginal; }
    public String getCausaError() { return causaError; }
    public void setCausaError(String causaError) { this.causaError = causaError; }
    public int getIntentosRealizados() { return intentosRealizados; }
    public void setIntentosRealizados(int intentosRealizados) { this.intentosRealizados = intentosRealizados; }
    public String getFechaFallo() { return fechaFallo; }
    public void setFechaFallo(String fechaFallo) { this.fechaFallo = fechaFallo; }
}