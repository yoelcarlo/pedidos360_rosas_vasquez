package cl.duoc.pedidos360.backend.consumer.kinesis;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;

import software.amazon.kinesis.lifecycle.events.InitializationInput;
import software.amazon.kinesis.lifecycle.events.LeaseLostInput;
import software.amazon.kinesis.lifecycle.events.ProcessRecordsInput;
import software.amazon.kinesis.lifecycle.events.ShardEndedInput;
import software.amazon.kinesis.lifecycle.events.ShutdownRequestedInput;
import software.amazon.kinesis.processor.ShardRecordProcessor;
import software.amazon.kinesis.retrieval.KinesisClientRecord;

/**
 * Procesador de shard genérico de KCL.
 * Lee registros, deserializa JSON, delega al manejador de errores y hace checkpoint
 * para garantizar que un evento defectuoso nunca detenga el avance del shard.
 */
public class GenericKinesisRecordProcessor<T> implements ShardRecordProcessor {

    private static final Logger log = LoggerFactory.getLogger(GenericKinesisRecordProcessor.class);

    private final String consumerGroup;
    private final String streamName;
    private final Class<T> dtoClass;
    private final Function<T, String> eventIdExtractor;
    private final Function<T, String> correlationIdExtractor;
    private final Consumer<T> domainAction;
    private final KinesisErrorHandler errorHandler;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private String shardId;

    public GenericKinesisRecordProcessor(String consumerGroup, String streamName, Class<T> dtoClass,
                                         Function<T, String> eventIdExtractor,
                                         Function<T, String> correlationIdExtractor,
                                         Consumer<T> domainAction,
                                         KinesisErrorHandler errorHandler) {
        this.consumerGroup = consumerGroup;
        this.streamName = streamName;
        this.dtoClass = dtoClass;
        this.eventIdExtractor = eventIdExtractor;
        this.correlationIdExtractor = correlationIdExtractor;
        this.domainAction = domainAction;
        this.errorHandler = errorHandler;
    }

    @Override
    public void initialize(InitializationInput initializationInput) {
        this.shardId = initializationInput.shardId();
        log.info("[KCL-INIT] app={} | stream={} | shardId={} | seq={}",
                consumerGroup, streamName, shardId, initializationInput.extendedSequenceNumber());
    }

    @Override
    public void processRecords(ProcessRecordsInput input) {
        for (KinesisClientRecord record : input.records()) {
            byte[] bytes = new byte[record.data().remaining()];
            record.data().get(bytes);
            String rawJson = new String(bytes, StandardCharsets.UTF_8);

            try {
                T dto = objectMapper.readValue(rawJson, dtoClass);
                errorHandler.ejecutarConResiliencia(
                        consumerGroup,
                        streamName,
                        eventIdExtractor.apply(dto),
                        correlationIdExtractor.apply(dto),
                        rawJson,
                        dto,
                        domainAction
                );
            } catch (Exception e) {
                errorHandler.enviarErrorDeserializacionADls(consumerGroup, streamName, rawJson, e.getMessage());
            }
        }

        // Checkpoint al finalizar el lote del shard
        try {
            input.checkpointer().checkpoint();
            log.debug("[KCL-CHECKPOINT] Avance guardado | app={} | shardId={}", consumerGroup, shardId);
        } catch (Exception e) {
            log.error("[KCL-CHECKPOINT] Error guardando checkpoint | app={} | shardId={} | causa={}",
                    consumerGroup, shardId, e.getMessage());
        }
    }

    @Override
    public void leaseLost(LeaseLostInput leaseLostInput) {
        log.warn("[KCL-LEASE-LOST] app={} perdió el shard={}", consumerGroup, shardId);
    }

    @Override
    public void shardEnded(ShardEndedInput shardEndedInput) {
        try {
            shardEndedInput.checkpointer().checkpoint();
            log.info("[KCL-SHARD-ENDED] app={} finalizó shard={}", consumerGroup, shardId);
        } catch (Exception e) {
            log.error("[KCL-SHARD-ENDED] Error en checkpoint final | shardId={}", shardId, e);
        }
    }

    @Override
    public void shutdownRequested(ShutdownRequestedInput shutdownRequestedInput) {
        try {
            shutdownRequestedInput.checkpointer().checkpoint();
            log.info("[KCL-SHUTDOWN] Checkpoint guardado al apagar | app={} | shardId={}", consumerGroup, shardId);
        } catch (Exception e) {
            log.error("[KCL-SHUTDOWN] Error en checkpoint de apagado | shardId={}", shardId, e);
        }
    }
}