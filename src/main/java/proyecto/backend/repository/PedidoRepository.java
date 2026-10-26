package proyecto.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import proyecto.backend.model.Pedido;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    List<Pedido> findByIdClienteOrderByFechaDesc(Long idCliente);

    List<Pedido> findByEstado(String estado);

    List<Pedido> findByTipoPedido(String tipoPedido);

    List<Pedido> findByFechaBetween(LocalDateTime inicio, LocalDateTime fin);

    List<Pedido> findAllByOrderByFechaDesc();
}
