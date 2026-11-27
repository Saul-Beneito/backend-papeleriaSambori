package proyecto.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDateTime;

@Entity
@Table(name = "pedidos")
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido")
    private Long idPedido;

    @Column(name = "id_cliente", nullable = false)
    private Long idCliente;

    @Column(name = "tipo_pedido", nullable = false)
    private String tipoPedido; // FOTOCOPIAS, FOTOGRAFIAS, LIBRO (y COMPRA en pedidos antiguos)

    @Column(name = "detalles_pedido", length = 65535, columnDefinition = "TEXT")
    private String detallesPedido; // JSON o texto descriptivo del pedido

    @Column(name = "monto_total", nullable = false)
    private Double montoTotal;

    @Column(name = "estado", nullable = false)
    private String estado; // PENDIENTE, EN_PROCESO, LISTO, ENTREGADO, CANCELADO

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    /** Si el archivo adjunto sigue en el servidor. No se guarda en la base de datos: lo rellena PedidoService. */
    @Transient
    private boolean archivoDisponible;

    public Pedido() {
        this.fecha = LocalDateTime.now();
        this.estado = "PENDIENTE";
    }

    public Pedido(Long idCliente, String tipoPedido, String detallesPedido, Double montoTotal, String estado, LocalDateTime fecha) {
        this.idCliente = idCliente;
        this.tipoPedido = tipoPedido;
        this.detallesPedido = detallesPedido;
        this.montoTotal = montoTotal;
        this.estado = estado != null ? estado : "PENDIENTE";
        this.fecha = fecha != null ? fecha : LocalDateTime.now();
    }

    public Long getIdPedido() {
        return idPedido;
    }

    public void setIdPedido(Long idPedido) {
        this.idPedido = idPedido;
    }

    public Long getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(Long idCliente) {
        this.idCliente = idCliente;
    }

    public String getTipoPedido() {
        return tipoPedido;
    }

    public void setTipoPedido(String tipoPedido) {
        this.tipoPedido = tipoPedido;
    }

    public String getDetallesPedido() {
        return detallesPedido;
    }

    public void setDetallesPedido(String detallesPedido) {
        this.detallesPedido = detallesPedido;
    }

    public Double getMontoTotal() {
        return montoTotal;
    }

    public void setMontoTotal(Double montoTotal) {
        this.montoTotal = montoTotal;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public void setFecha(LocalDateTime fecha) {
        this.fecha = fecha;
    }

    public boolean isArchivoDisponible() {
        return archivoDisponible;
    }

    public void setArchivoDisponible(boolean archivoDisponible) {
        this.archivoDisponible = archivoDisponible;
    }
}
