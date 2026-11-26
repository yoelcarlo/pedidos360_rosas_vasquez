package cl.duoc.pedidos360.backend.consumer.kinesis;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import cl.duoc.pedidos360.backend.config.KinesisProperties;
import cl.duoc.pedidos360.backend.dto.AnaliticaEventoDto;
import cl.duoc.pedidos360.backend.dto.PedidoEventoDto;
import cl.duoc.pedidos360.backend.service.domain.AnaliticaDomainService;
import cl.duoc.pedidos360.backend.service.domain.NotificacionPedidoDomainService;
import cl.duoc.pedidos360.backend.service.domain.ProcesamientoPedidoDomainService;
import software.amazon.awssdk.services.cloudwatch.CloudWatchAsyncClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbAsyncClient;
import software.amazon.awssdk.services.kinesis.KinesisAsyncClient;
import software.amazon.kinesis.common.ConfigsBuilder;
import software.amazon.kinesis.common.InitialPositionInStream;
import software.amazon.kinesis.common.InitialPositionInStreamExtended;
import software.amazon.kinesis.coordinator.Scheduler;
import software.amazon.kinesis.processor.ShardRecordProcessorFactory;
import software.amazon.kinesis.retrieval.polling.PollingConfig;

/**
 * Arranca los Consumer Groups de KCL:
 * - 2 aplicaciones consumidoras distintas sobre pedidos360-eventos-pedidos (Procesamiento y Notificaciones)
 * - 1 aplicación consumidora sobre pedidos360-analitica-metricas (Analítica)
 * Cada instancia genera un workerId único para repartirse los shards automáticamente.
 */
@Component
public class KinesisConsumersRunner {

    private static final Logger log = LoggerFactory.getLogger(KinesisConsumersRunner.class);

    @Value("${aws.kinesis.consumers.enabled:false}")
    private boolean consumersEnabled;

    private final KinesisAsyncClient kinesisAsyncClient;
    private final DynamoDbAsyncClient dynamoDbAsyncClient;
    private final CloudWatchAsyncClient cloudWatchAsyncClient;
    private final KinesisProperties properties;
    private final KinesisErrorHandler errorHandler;
    private final ProcesamientoPedidoDomainService procesamientoService;
    private final NotificacionPedidoDomainService notificacionService;
    private final AnaliticaDomainService analiticaService;

    public KinesisConsumersRunner(KinesisAsyncClient kinesisAsyncClient,
                                  DynamoDbAsyncClient dynamoDbAsyncClient,
                                  CloudWatchAsyncClient cloudWatchAsyncClient,
                                  KinesisProperties properties,
                                  KinesisErrorHandler errorHandler,
                                  ProcesamientoPedidoDomainService procesamientoService,
                                  NotificacionPedidoDomainService notificacionService,
                                  AnaliticaDomainService analiticaService) {
        this.kinesisAsyncClient = kinesisAsyncClient;
        this.dynamoDbAsyncClient = dynamoDbAsyncClient;
        this.cloudWatchAsyncClient = cloudWatchAsyncClient;
        this.properties = properties;
        this.errorHandler = errorHandler;
        this.procesamientoService = procesamientoService;
        this.notificacionService = notificacionService;
        this.analiticaService = analiticaService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciarConsumidores() {
        if (!consumersEnabled) {
            log.info("[KCL-RUNNER] Consumidores KCL desactivados (aws.kinesis.consumers.enabled=false).");
            return;
        }

        String streamPedidos = properties.getStreams().getPedidos().getName();
        String streamAnalitica = properties.getStreams().getAnalitica().getName();

        // Consumer Group 1 sobre stream de pedidos: Procesamiento
        iniciarScheduler(
                properties.getConsumers().getProcesamientoApp(),
                streamPedidos,
                () -> new GenericKinesisRecordProcessor<>(
                        properties.getConsumers().getProcesamientoApp(),
                        streamPedidos,
                        PedidoEventoDto.class,
                        PedidoEventoDto::getEventId,
                        PedidoEventoDto::getCorrelationId,
                        procesamientoService::procesar,
                        errorHandler
                )
        );

        // Consumer Group 2 sobre el MISMO stream de pedidos: Notificaciones
        iniciarScheduler(
                properties.getConsumers().getNotificacionesApp(),
                streamPedidos,
                () -> new GenericKinesisRecordProcessor<>(
                        properties.getConsumers().getNotificacionesApp(),
                        streamPedidos,
                        PedidoEventoDto.class,
                        PedidoEventoDto::getEventId,
                        PedidoEventoDto::getCorrelationId,
                        notificacionService::notificar,
                        errorHandler
                )
        );

        // Consumer Group 3 sobre stream de analítica
        iniciarScheduler(
                properties.getConsumers().getAnaliticaApp(),
                streamAnalitica,
                () -> new GenericKinesisRecordProcessor<>(
                        properties.getConsumers().getAnaliticaApp(),
                        streamAnalitica,
                        AnaliticaEventoDto.class,
                        AnaliticaEventoDto::getEventId,
                        AnaliticaEventoDto::getCorrelationId,
                        analiticaService::registrarMetrica,
                        errorHandler
                )
        );
    }

    private void iniciarScheduler(String appName, String streamName, ShardRecordProcessorFactory factory) {
        String workerId = appName + "-worker-" + UUID.randomUUID().toString().substring(0, 8);

        ConfigsBuilder configsBuilder = new ConfigsBuilder(
                streamName,
                appName,
                kinesisAsyncClient,
                dynamoDbAsyncClient,
                cloudWatchAsyncClient,
                workerId,
                factory
        );

        InitialPositionInStream position = "LATEST".equalsIgnoreCase(properties.getInitialPosition())
                ? InitialPositionInStream.LATEST
                : InitialPositionInStream.TRIM_HORIZON;

        Scheduler scheduler = new Scheduler(
                configsBuilder.checkpointConfig(),
                configsBuilder.coordinatorConfig(),
                configsBuilder.leaseManagementConfig(),
                configsBuilder.lifecycleConfig(),
                configsBuilder.metricsConfig(),
                configsBuilder.processorConfig(),
                configsBuilder.retrievalConfig()
                        .retrievalSpecificConfig(new PollingConfig(streamName, kinesisAsyncClient))
                        .initialPositionInStreamExtended(InitialPositionInStreamExtended.newInitialPosition(position))
        );

        Thread thread = new Thread(scheduler, "kcl-" + appName);
        thread.setDaemon(true);
        thread.start();

        log.info("[KCL-RUNNER] Iniciado consumer group={} sobre stream={} con workerId={}", appName, streamName, workerId);
    }
}