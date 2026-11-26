package cl.duoc.pedidos360.backend.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO tipado para el stream de analítica y métricas en tiempo real.
 * - cliente: se usa como Partition Key para distribuir carga y agrupar métricas por cliente.
 */
public class AnaliticaEventoDto {

    private String eventId;
    private String correlationId;
    private Long pedidoId;
    private String cliente;
    private Double monto;
    private String categoriaMetrica; // Ej: VENTA_REGISTRADA, TICKET_ALTO
    private String timestamp;

    public AnaliticaEventoDto() {
    }

    public AnaliticaEventoDto(String correlationId, Long pedidoId, String cliente, Double monto, String categoriaMetrica) {
        this.eventId = UUID.randomUUID().toString();
        this.correlationId = correlationId != null ? correlationId : UUID.randomUUID().toString();
        this.pedidoId = pedidoId;
        this.cliente = cliente;
        this.monto = monto;
        this.categoriaMetrica = categoriaMetrica;
        this.timestamp = Instant.now().toString();
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public Long getPedidoId() { return pedidoId; }
    public void setPedidoId(Long pedidoId) { this.pedidoId = pedidoId; }
    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }
    public Double getMonto() { return monto; }
    public void setMonto(Double monto) { this.monto = monto; }
    public String getCategoriaMetrica() { return categoriaMetrica; }
    public void setCategoriaMetrica(String categoriaMetrica) { this.categoriaMetrica = categoriaMetrica; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}