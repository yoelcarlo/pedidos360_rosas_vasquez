package cl.duoc.pedidos360.backend.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.duoc.pedidos360.backend.dto.PedidoEventoDto;
import cl.duoc.pedidos360.backend.publisher.KinesisEventPublisher;
import cl.duoc.pedidos360.backend.service.domain.AnaliticaDomainService;
import cl.duoc.pedidos360.backend.service.domain.NotificacionPedidoDomainService;

@RestController
@RequestMapping("/api/streaming")
@CrossOrigin(origins = "*")
public class StreamingController {

    private final NotificacionPedidoDomainService notificacionService;
    private final AnaliticaDomainService analiticaService;
    private final KinesisEventPublisher kinesisPublisher;

    public StreamingController(NotificacionPedidoDomainService notificacionService,
                               AnaliticaDomainService analiticaService,
                               KinesisEventPublisher kinesisPublisher) {
        this.notificacionService = notificacionService;
        this.analiticaService = analiticaService;
        this.kinesisPublisher = kinesisPublisher;
    }

    @GetMapping("/notificaciones")
    public ResponseEntity<?> obtenerNotificaciones() {
        return ResponseEntity.ok(notificacionService.obtenerUltimasNotificaciones());
    }

    @GetMapping("/metricas")
    public ResponseEntity<?> obtenerMetricas() {
        return ResponseEntity.ok(analiticaService.obtenerResumenMetricas());
    }

    @PostMapping("/simular-error-irrecuperable")
    public ResponseEntity<?> simularErrorIrrecuperable() {
        PedidoEventoDto eventoMalo = new PedidoEventoDto(
                "PEDIDO_CREADO", 9999L, "Cliente Prueba DLS", "Evento con monto negativo", -500.0, "ERROR"
        );
        kinesisPublisher.publicarEventoPedido(eventoMalo);
        return ResponseEntity.ok(Map.of(
                "mensaje", "Evento irrecuperable publicado en Kinesis (irá al DLS)",
                "eventId", eventoMalo.getEventId(),
                "correlationId", eventoMalo.getCorrelationId()
        ));
    }

    @PostMapping("/simular-error-transitorio")
    public ResponseEntity<?> simularErrorTransitorio() {
        PedidoEventoDto eventoTransitorio = new PedidoEventoDto(
                "PEDIDO_CREADO", 9998L, "Cliente Prueba Reintento", "ERROR_TRANSITORIO simulado", 15000.0, "PENDIENTE"
        );
        kinesisPublisher.publicarEventoPedido(eventoTransitorio);
        return ResponseEntity.ok(Map.of(
                "mensaje", "Evento con error transitorio publicado (se reintentará con backoff y luego irá al DLS)",
                "eventId", eventoTransitorio.getEventId(),
                "correlationId", eventoTransitorio.getCorrelationId()
        ));
    }
}