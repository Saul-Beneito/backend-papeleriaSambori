package proyecto.backend.dto;

import java.util.List;

public class SolicitudCompraDTO {
    private Long idCliente;
    private List<ItemCompraDTO> items;
    private String notas;

    public SolicitudCompraDTO() {
    }

    public SolicitudCompraDTO(Long idCliente, List<ItemCompraDTO> items, String notas) {
        this.idCliente = idCliente;
        this.items = items;
        this.notas = notas;
    }

    public Long getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(Long idCliente) {
        this.idCliente = idCliente;
    }

    public List<ItemCompraDTO> getItems() {
        return items;
    }

    public void setItems(List<ItemCompraDTO> items) {
        this.items = items;
    }

    public String getNotas() {
        return notas;
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }
}

