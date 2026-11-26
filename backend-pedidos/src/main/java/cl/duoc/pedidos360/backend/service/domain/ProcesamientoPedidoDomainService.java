package cl.duoc.pedidos360.backend.service.domain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import cl.duoc.pedidos360.backend.dto.AnaliticaEventoDto;
import cl.duoc.pedidos360.backend.dto.PedidoEventoDto;
import cl.duoc.pedidos360.backend.publisher.KinesisEventPublisher;

/**
 * Lógica de negocio del dominio de Procesamiento de Pedidos.
 * Completamente desacoplada de la infraestructura de KCL.
 */
@Service
public class ProcesamientoPedidoDomainService {

    private static final Logger log = LoggerFactory.getLogger(ProcesamientoPedidoDomainService.class);
    private final KinesisEventPublisher publisher;

    public ProcesamientoPedidoDomainService(KinesisEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void procesar(PedidoEventoDto evento) {
        // 1. Validación de contenido (errores irrecuperables -> van al DLS)
        if (evento.getPedidoId() == null || evento.getCliente() == null || evento.getCliente().isBlank()) {
            throw new IllegalArgumentException("Evento inválido: pedidoId y cliente son obligatorios");
        }
        if (evento.getMonto() == null || evento.getMonto() <= 0) {
            throw new IllegalArgumentException("Evento inválido: el monto debe ser mayor a 0");
        }

        // 2. Simulación controlada de error transitorio (para pruebas y defensa)
        if (evento.getDescripcion() != null && evento.getDescripcion().contains("ERROR_TRANSITORIO")) {
            throw new RuntimeException("Fallo transitorio simulado de conexión externa");
        }

        // 3. Procesamiento de negocio y derivación al stream de analítica
        log.info("[DOMINIO-PROCESAMIENTO] Pedido procesado correctamente | pedidoId={} | cliente={} | monto={} | correlationId={}",
                evento.getPedidoId(), evento.getCliente(), evento.getMonto(), evento.getCorrelationId());

        String categoria = evento.getMonto() >= 50000 ? "TICKET_ALTO" : "VENTA_ESTANDAR";
        AnaliticaEventoDto analitica = new AnaliticaEventoDto(
                evento.getCorrelationId(),
                evento.getPedidoId(),
                evento.getCliente(),
                evento.getMonto(),
                categoria
        );
        publisher.publicarEventoAnalitica(analitica);
    }
}