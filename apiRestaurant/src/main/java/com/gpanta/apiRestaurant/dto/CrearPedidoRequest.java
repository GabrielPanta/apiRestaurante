package com.gpanta.apiRestaurant.dto;

import java.util.List;

import com.gpanta.apiRestaurant.model.TipoPedido;

import lombok.Data;

@Data
public class CrearPedidoRequest {
    private Long mesaId;
    private TipoPedido tipoPedido;
    private String nombreCliente;
    private List<ItemPedidoDTO> items;
}
