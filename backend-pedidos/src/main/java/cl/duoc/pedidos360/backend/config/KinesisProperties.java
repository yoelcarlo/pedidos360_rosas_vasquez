package cl.duoc.pedidos360.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Centraliza toda la configuración de Amazon Kinesis Data Streams.
 * Evita valores sueltos (hardcoded) en productores y consumidores.
 */
@Configuration
@ConfigurationProperties(prefix = "aws.kinesis")
public class KinesisProperties {

    private String region;
    private Streams streams = new Streams();
    private Consumers consumers = new Consumers();
    private String initialPosition;
    private int maxRetries;
    private long retryBackoffMs;
    private int apiTimeoutSeconds;

    public static class Streams {
        private StreamConfig pedidos = new StreamConfig();
        private StreamConfig analitica = new StreamConfig();
        private StreamConfig dls = new StreamConfig();

        public StreamConfig getPedidos() { return pedidos; }
        public void setPedidos(StreamConfig pedidos) { this.pedidos = pedidos; }
        public StreamConfig getAnalitica() { return analitica; }
        public void setAnalitica(StreamConfig analitica) { this.analitica = analitica; }
        public StreamConfig getDls() { return dls; }
        public void setDls(StreamConfig dls) { this.dls = dls; }
    }

    public static class StreamConfig {
        private String name;
        private int shards;
        private int retentionHours;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public int getShards() { return shards; }
        public void setShards(int shards) { this.shards = shards; }
        public int getRetentionHours() { return retentionHours; }
        public void setRetentionHours(int retentionHours) { this.retentionHours = retentionHours; }
    }

    public static class Consumers {
        private String procesamientoApp;
        private String notificacionesApp;
        private String analiticaApp;

        public String getProcesamientoApp() { return procesamientoApp; }
        public void setProcesamientoApp(String procesamientoApp) { this.procesamientoApp = procesamientoApp; }
        public String getNotificacionesApp() { return notificacionesApp; }
        public void setNotificacionesApp(String notificacionesApp) { this.notificacionesApp = notificacionesApp; }
        public String getAnaliticaApp() { return analiticaApp; }
        public void setAnaliticaApp(String analiticaApp) { this.analiticaApp = analiticaApp; }
    }

    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Streams getStreams() { return streams; }
    public void setStreams(Streams streams) { this.streams = streams; }
    public Consumers getConsumers() { return consumers; }
    public void setConsumers(Consumers consumers) { this.consumers = consumers; }
    public String getInitialPosition() { return initialPosition; }
    public void setInitialPosition(String initialPosition) { this.initialPosition = initialPosition; }
    public int getMaxRetries() { return maxRetries; }
    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
    public long getRetryBackoffMs() { return retryBackoffMs; }
    public void setRetryBackoffMs(long retryBackoffMs) { this.retryBackoffMs = retryBackoffMs; }
    public int getApiTimeoutSeconds() { return apiTimeoutSeconds; }
    public void setApiTimeoutSeconds(int apiTimeoutSeconds) { this.apiTimeoutSeconds = apiTimeoutSeconds; }
}