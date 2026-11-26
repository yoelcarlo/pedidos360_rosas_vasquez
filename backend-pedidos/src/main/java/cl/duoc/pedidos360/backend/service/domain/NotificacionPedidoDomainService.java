package cl.duoc.pedidos360.backend.service.domain;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import cl.duoc.pedidos360.backend.dto.PedidoEventoDto;

/**
 * Segundo consumer group independiente sobre el mismo stream de pedidos.
 * Mantiene un registro en memoria de notificaciones en tiempo real para el frontend.
 */
@Service
public class NotificacionPedidoDomainService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionPedidoDomainService.class);
    private final List<String> ultimasNotificaciones = new CopyOnWriteArrayList<>();

    public void notificar(PedidoEventoDto evento) {
        if (evento.getCliente() == null || evento.getCliente().isBlank()) {
            throw new IllegalArgumentException("No se puede notificar sin cliente definido");
        }

        String mensaje = String.format("Pedido #%d de %s (%s) - $%.0f [%s]",
                evento.getPedidoId(), evento.getCliente(), evento.getTipoEvento(),
                evento.getMonto() != null ? evento.getMonto() : 0.0, evento.getTimestamp());

        ultimasNotificaciones.add(0, mensaje);
        if (ultimasNotificaciones.size() > 20) {
            ultimasNotificaciones.remove(ultimasNotificaciones.size() - 1);
        }

        log.info("[DOMINIO-NOTIFICACIONES] Notificación generada | eventId={} | correlationId={} | msg={}",
                evento.getEventId(), evento.getCorrelationId(), mensaje);
    }

    public List<String> obtenerUltimasNotificaciones() {
        return ultimasNotificaciones;
    }
}