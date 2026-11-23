package proyecto.backend.dto;

import java.util.List;

public record SolicitudCompraDTO(Long idCliente, List<ItemCompraDTO> items, String notas) {
}
