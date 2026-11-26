# ==============================================================================
# Script repetible de infraestructura AWS - Pedidos360 (Evaluación Parcial 3)
# Crea:
#   1) pedidos360-eventos-pedidos    (3 shards, PROVISIONED, retención 24h)
#   2) pedidos360-analitica-metricas (3 shards, PROVISIONED, retención 48h)
#   3) pedidos360-dead-letter-stream (1 shard,  PROVISIONED, retención 168h / 7 días)
#   4) Alarma de CloudWatch sobre retraso de consumo (GetRecords.IteratorAgeMilliseconds)
# ==============================================================================

$REGION = "us-east-1"

Write-Host ">>> 1. Creando stream transaccional: pedidos360-eventos-pedidos (3 shards, 24h)..." -ForegroundColor Cyan
aws kinesis create-stream `
    --stream-name pedidos360-eventos-pedidos `
    --shard-count 3 `
    --stream-mode-details StreamMode=PROVISIONED `
    --region $REGION

Write-Host ">>> 2. Creando stream de analítica: pedidos360-analitica-metricas (3 shards, 48h)..." -ForegroundColor Cyan
aws kinesis create-stream `
    --stream-name pedidos360-analitica-metricas `
    --shard-count 3 `
    --stream-mode-details StreamMode=PROVISIONED `
    --region $REGION

Write-Host ">>> 3. Creando Dead Letter Stream: pedidos360-dead-letter-stream (1 shard, 168h)..." -ForegroundColor Cyan
aws kinesis create-stream `
    --stream-name pedidos360-dead-letter-stream `
    --shard-count 1 `
    --stream-mode-details StreamMode=PROVISIONED `
    --region $REGION

Write-Host ">>> Esperando a que los streams pasen a estado ACTIVE..." -ForegroundColor Yellow
aws kinesis wait stream-exists --stream-name pedidos360-eventos-pedidos --region $REGION
aws kinesis wait stream-exists --stream-name pedidos360-analitica-metricas --region $REGION
aws kinesis wait stream-exists --stream-name pedidos360-dead-letter-stream --region $REGION

Write-Host ">>> 4. Ajustando periodos de retención diferenciados..." -ForegroundColor Cyan
# pedidos360-eventos-pedidos mantiene 24h por defecto (flujo transaccional en tiempo real)
# pedidos360-analitica-metricas sube a 48h (permite reprocesar reportes y métricas)
aws kinesis increase-stream-retention-period `
    --stream-name pedidos360-analitica-metricas `
    --retention-period-hours 48 `
    --region $REGION

# pedidos360-dead-letter-stream sube a 168h / 7 días (auditoría y recuperación de fallos)
aws kinesis increase-stream-retention-period `
    --stream-name pedidos360-dead-letter-stream `
    --retention-period-hours 168 `
    --region $REGION

Write-Host ">>> 5. Creando alarma de CloudWatch sobre retraso de consumo (IteratorAge)..." -ForegroundColor Cyan
aws cloudwatch put-metric-alarm `
    --alarm-name "Pedidos360-Kinesis-RetrasoConsumo" `
    --alarm-description "Alerta cuando el retraso de consumo en pedidos360-eventos-pedidos supera los 60 segundos (60000 ms)" `
    --namespace "AWS/Kinesis" `
    --metric-name "GetRecords.IteratorAgeMilliseconds" `
    --dimensions Name=StreamName,Value=pedidos360-eventos-pedidos `
    --statistic Maximum `
    --period 60 `
    --evaluation-periods 2 `
    --threshold 60000 `
    --comparison-operator GreaterThanThreshold `
    --treat-missing-data notBreaching `
    --region $REGION

Write-Host ">>> Infraestructura de Kinesis y CloudWatch lista." -ForegroundColor Green