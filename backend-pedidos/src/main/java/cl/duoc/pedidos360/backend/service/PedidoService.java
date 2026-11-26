package cl.duoc.pedidos360.backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import cl.duoc.pedidos360.backend.dto.PedidoEventoDto;
import cl.duoc.pedidos360.backend.model.Pedido;
import cl.duoc.pedidos360.backend.publisher.KinesisEventPublisher;
import cl.duoc.pedidos360.backend.publisher.PedidoSnsPublisher;
import cl.duoc.pedidos360.backend.repository.PedidoRepository;

@Service
public class PedidoService {

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private KinesisEventPublisher kinesisPublisher;

    @Autowired
    private PedidoSnsPublisher snsPublisher;

    public Pedido guardarPedido(Pedido pedido) {
        // 1. Guardar el pedido en la base de datos MySQL
        Pedido pedidoGuardado = pedidoRepository.save(pedido);

        // 2. Notificar a AWS SNS (Parcial 2 - se mantiene intacto)
        try {
            snsPublisher.publicarPedido(pedidoGuardado);
            System.out.println("✅ Evento publicado en SNS para el pedido: " + pedidoGuardado.getId());
        } catch (Exception e) {
            System.err.println("❌ ERROR al publicar en SNS: " + e.getMessage());
            e.printStackTrace();
        }

        // 3. Publicar evento en Amazon Kinesis Data Streams (Parcial 3)
        try {
            Double monto = pedidoGuardado.getTotal() != null
                    ? pedidoGuardado.getTotal().doubleValue()
                    : 0.0;

            PedidoEventoDto eventoKinesis = new PedidoEventoDto(
                    "PEDIDO_CREADO",
                    pedidoGuardado.getId(),
                    "Cliente-" + pedidoGuardado.getId(),
                    pedidoGuardado.getDescripcion(),
                    monto,
                    "CREADO"
            );
            kinesisPublisher.publicarEventoPedido(eventoKinesis);
            System.out.println("✅ Evento publicado en Kinesis para el pedido: " + pedidoGuardado.getId());
        } catch (Exception e) {
            System.err.println("⚠️ Advertencia: no se pudo publicar en Kinesis: " + e.getMessage());
        }

        // 4. Retornar el pedido
        return pedidoGuardado;
    }
}