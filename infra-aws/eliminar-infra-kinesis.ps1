# ==============================================================================
# Script de limpieza - Pedidos360
# Elimina streams de Kinesis, alarma de CloudWatch y tablas de leases de KCL
# para evitar consumo de créditos en AWS Academy Learner Lab.
# ==============================================================================

$REGION = "us-east-1"

Write-Host ">>> Eliminando streams de Kinesis..." -ForegroundColor Yellow
aws kinesis delete-stream --stream-name pedidos360-eventos-pedidos --enforce-consumer-deletion --region $REGION
aws kinesis delete-stream --stream-name pedidos360-analitica-metricas --enforce-consumer-deletion --region $REGION
aws kinesis delete-stream --stream-name pedidos360-dead-letter-stream --enforce-consumer-deletion --region $REGION

Write-Host ">>> Eliminando alarma de CloudWatch..." -ForegroundColor Yellow
aws cloudwatch delete-alarms --alarm-names "Pedidos360-Kinesis-RetrasoConsumo" --region $REGION

Write-Host ">>> Eliminando tablas de coordinación de KCL en DynamoDB (si existen)..." -ForegroundColor Yellow
aws dynamodb delete-table --table-name pedidos360-cg-procesamiento --region $REGION 2>$null
aws dynamodb delete-table --table-name pedidos360-cg-notificaciones --region $REGION 2>$null
aws dynamodb delete-table --table-name pedidos360-cg-analitica --region $REGION 2>$null

Write-Host ">>> Limpieza completada." -ForegroundColor Green