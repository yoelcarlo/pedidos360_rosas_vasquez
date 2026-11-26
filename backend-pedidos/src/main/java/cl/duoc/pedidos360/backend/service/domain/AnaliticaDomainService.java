package cl.duoc.pedidos360.backend.service.domain;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.DoubleAdder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import cl.duoc.pedidos360.backend.dto.AnaliticaEventoDto;

/**
 * Lógica de negocio para analítica en tiempo real (stream pedidos360-analitica-metricas).
 */
@Service
public class AnaliticaDomainService {

    private static final Logger log = LoggerFactory.getLogger(AnaliticaDomainService.class);

    private final AtomicInteger totalEventosProcesados = new AtomicInteger(0);
    private final DoubleAdder montoTotalAcumulado = new DoubleAdder();
    private final Map<String, Integer> conteoPorCategoria = new ConcurrentHashMap<>();

    public void registrarMetrica(AnaliticaEventoDto evento) {
        if (evento.getMonto() == null || evento.getMonto() <= 0) {
            throw new IllegalArgumentException("Métrica inválida: monto debe ser positivo");
        }

        totalEventosProcesados.incrementAndGet();
        montoTotalAcumulado.add(evento.getMonto());
        conteoPorCategoria.merge(evento.getCategoriaMetrica(), 1, Integer::sum);

        log.info("[DOMINIO-ANALITICA] Métrica actualizada | pedidoId={} | categoria={} | totalAcumulado={} | correlationId={}",
                evento.getPedidoId(), evento.getCategoriaMetrica(), montoTotalAcumulado.sum(), evento.getCorrelationId());
    }

    public Map<String, Object> obtenerResumenMetricas() {
        return Map.of(
                "totalEventosProcesados", totalEventosProcesados.get(),
                "montoTotalAcumulado", montoTotalAcumulado.sum(),
                "conteoPorCategoria", conteoPorCategoria
        );
    }
}