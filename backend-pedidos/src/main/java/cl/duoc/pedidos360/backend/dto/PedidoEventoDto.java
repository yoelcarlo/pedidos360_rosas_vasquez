package cl.duoc.pedidos360.backend.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO tipado para eventos del flujo transaccional de pedidos.
 * - eventId: permite idempotencia (detectar y tolerar duplicados).
 * - correlationId: trazabilidad en logs de punta a punta.
 * - pedidoId: se usa como Partition Key para garantizar orden por pedido en un mismo shard.
 */
public class PedidoEventoDto {

    private String eventId;
    private String correlationId;
    private String tipoEvento; // Ej: PEDIDO_CREADO, PEDIDO_ACTUALIZADO, PEDIDO_CANCELADO
    private Long pedidoId;
    private String cliente;
    private String descripcion;
    private Double monto;
    private String estado;
    private String timestamp;

    public PedidoEventoDto() {
    }

    public PedidoEventoDto(String tipoEvento, Long pedidoId, String cliente, String descripcion, Double monto, String estado) {
        this.eventId = UUID.randomUUID().toString();
        this.correlationId = UUID.randomUUID().toString();
        this.tipoEvento = tipoEvento;
        this.pedidoId = pedidoId;
        this.cliente = cliente;
        this.descripcion = descripcion;
        this.monto = monto;
        this.estado = estado;
        this.timestamp = Instant.now().toString();
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
    public String getTipoEvento() { return tipoEvento; }
    public void setTipoEvento(String tipoEvento) { this.tipoEvento = tipoEvento; }
    public Long getPedidoId() { return pedidoId; }
    public void setPedidoId(Long pedidoId) { this.pedidoId = pedidoId; }
    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public Double getMonto() { return monto; }
    public void setMonto(Double monto) { this.monto = monto; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}