package com.gpanta.apiRestaurant.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.gpanta.apiRestaurant.exception.BusinessException;
import com.gpanta.apiRestaurant.model.EstadoMesa;
import com.gpanta.apiRestaurant.model.EstadoPedido;
import com.gpanta.apiRestaurant.model.Mesa;
import com.gpanta.apiRestaurant.model.Pedido;
import com.gpanta.apiRestaurant.repository.MesaRepository;
import com.gpanta.apiRestaurant.repository.PedidoRepository;

@Service
public class MesaService {

    private static final List<EstadoPedido> ESTADOS_ACTIVOS = List.of(
            EstadoPedido.PENDIENTE,
            EstadoPedido.EN_PREPARACION,
            EstadoPedido.LISTO
    );

    @Autowired
    private MesaRepository mesaRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    public Mesa crear(Mesa mesa) {

        if (mesaRepository.existsByNumero(mesa.getNumero())) {
            throw new BusinessException("Ya existe una mesa con ese número");
        }

        mesa.setEstado(EstadoMesa.LIBRE);
        return mesaRepository.save(mesa);
    }

    public List<Mesa> listar() {
        return mesaRepository.findAll();
    }

    public Mesa cambiarEstado(Long id, EstadoMesa estado) {

        Mesa mesa = mesaRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Mesa no encontrada"));

        if (estado == EstadoMesa.LIBRE || estado == EstadoMesa.RESERVADA) {
            List<Pedido> pedidosActivos = pedidoRepository.findByMesaIdAndEstadoIn(id, ESTADOS_ACTIVOS);
            if (!pedidosActivos.isEmpty()) {
                EstadoPedido estadoPedido = pedidosActivos.get(0).getEstado();
                if (estadoPedido == EstadoPedido.EN_PREPARACION) {
                    throw new BusinessException("No se puede cambiar la mesa porque tiene un pedido en cocina");
                } else if (estadoPedido == EstadoPedido.LISTO) {
                    throw new BusinessException("No se puede cambiar la mesa porque tiene un pedido listo pendiente de cobro");
                } else {
                    throw new BusinessException("No se puede cambiar la mesa porque tiene un pedido activo. Cancélalo primero si no se va a atender.");
                }
            }
        }

        mesa.setEstado(estado);
        return mesaRepository.save(mesa);
    }

    public void eliminar(Long id) {

        Mesa mesa = mesaRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Mesa no encontrada"));

        if (mesa.getEstado() == EstadoMesa.OCUPADA
                || !pedidoRepository.findByMesaIdAndEstadoIn(id, ESTADOS_ACTIVOS).isEmpty()) {
            throw new BusinessException("No se puede eliminar una mesa ocupada o con pedido activo");
        }

        if (pedidoRepository.existsByMesaId(id)) {
            throw new BusinessException("No se puede eliminar la mesa porque tiene historial de pedidos registrados");
        }

        mesaRepository.deleteById(id);
    }
}

