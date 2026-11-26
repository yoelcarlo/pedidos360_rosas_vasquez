import { useEffect, useState } from "react";
import { apiFetch } from "../apiFetch";

export default function StreamingPanel() {
  const [metricas, setMetricas] = useState({
    totalEventosProcesados: 0,
    montoTotalAcumulado: 0,
    conteoPorCategoria: {},
  });
  const [notificaciones, setNotificaciones] = useState([]);
  const [mensajeEstado, setMensajeEstado] = useState("");
  const [cargando, setCargando] = useState(false);

  const cargarDatosStreaming = async () => {
    try {
      const [resMetricas, resNotif] = await Promise.all([
        apiFetch("/api/streaming/metricas"),
        apiFetch("/api/streaming/notificaciones"),
      ]);

      if (resMetricas.ok) {
        const dataMetricas = await resMetricas.json();
        setMetricas(dataMetricas);
      }
      if (resNotif.ok) {
        const dataNotif = await resNotif.json();
        setNotificaciones(dataNotif);
      }
    } catch (err) {
      console.error("Error consultando datos de Kinesis:", err);
    }
  };

  // Actualiza automáticamente cada 5 segundos para reflejar eventos en tiempo real
  useEffect(() => {
    cargarDatosStreaming();
    const intervalo = setInterval(cargarDatosStreaming, 5000);
    return () => clearInterval(intervalo);
  }, []);

  const simularError = async (ruta, etiqueta) => {
    setCargando(true);
    setMensajeEstado("");
    try {
      const res = await apiFetch(ruta, { method: "POST" });
      const data = await res.json();
      setMensajeEstado(`${etiqueta}: ${data.mensaje || "Enviado"} (eventId: ${data.eventId || "N/A"})`);
    } catch (err) {
      setMensajeEstado(`Error al ejecutar ${etiqueta}: ${err.message}`);
    } finally {
      setCargando(false);
    }
  };

  return (
    <section style={{ marginTop: "2rem", padding: "1.5rem", border: "1px solid #444", borderRadius: "8px" }}>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "1rem" }}>
        <h2>Streaming en Tiempo Real (Amazon Kinesis)</h2>
        <button onClick={cargarDatosStreaming} disabled={cargando}>
          Actualizar ahora
        </button>
      </div>

      {/* Métricas del Consumer Group de Analítica */}
      <div style={{ display: "flex", gap: "1rem", flexWrap: "wrap", marginBottom: "1.5rem" }}>
        <div style={{ padding: "1rem", border: "1px solid #555", borderRadius: "6px", flex: 1 }}>
          <strong>Eventos Procesados</strong>
          <p style={{ fontSize: "1.5rem", margin: "0.5rem 0 0" }}>{metricas.totalEventosProcesados}</p>
        </div>
        <div style={{ padding: "1rem", border: "1px solid #555", borderRadius: "6px", flex: 1 }}>
          <strong>Monto Total Acumulado</strong>
          <p style={{ fontSize: "1.5rem", margin: "0.5rem 0 0" }}>
            ${Number(metricas.montoTotalAcumulado || 0).toLocaleString("es-CL")}
          </p>
        </div>
      </div>

      {/* Botones de prueba para Dead Letter Stream (DLS) */}
      <div style={{ marginBottom: "1.5rem" }}>
        <h3>Pruebas de Resiliencia y Dead Letter Stream (DLS)</h3>
        <div style={{ display: "flex", gap: "0.75rem", flexWrap: "wrap" }}>
          <button
            onClick={() => simularError("/api/streaming/simular-error-irrecuperable", "Error Irrecuperable")}
            disabled={cargando}
          >
            Simular Error Irrecuperable (DLS directo)
          </button>
          <button
            onClick={() => simularError("/api/streaming/simular-error-transitorio", "Error Transitorio")}
            disabled={cargando}
          >
            Simular Error Transitorio (Reintentos + DLS)
          </button>
        </div>
        {mensajeEstado && (
          <p style={{ marginTop: "0.75rem", padding: "0.5rem", background: "#222", borderRadius: "4px" }}>
            {mensajeEstado}
          </p>
        )}
      </div>

      {/* Notificaciones del Consumer Group 2 */}
      <div>
        <h3>Últimas Notificaciones (Consumer Group 2)</h3>
        {notificaciones.length === 0 ? (
          <p style={{ opacity: 0.7 }}>Aún no hay eventos procesados por el consumidor de notificaciones.</p>
        ) : (
          <ul style={{ textAlign: "left", maxHeight: "200px", overflowY: "auto" }}>
            {notificaciones.map((notif, idx) => (
              <li key={idx} style={{ marginBottom: "0.4rem" }}>
                {notif}
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}