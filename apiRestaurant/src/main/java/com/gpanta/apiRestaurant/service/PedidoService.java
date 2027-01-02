package com.gpanta.apiRestaurant.service;

import com.gpanta.apiRestaurant.dto.CrearPedidoRequest;
import com.gpanta.apiRestaurant.dto.ItemPedidoDTO;
import com.gpanta.apiRestaurant.model.EstadoMesa;
import com.gpanta.apiRestaurant.model.EstadoPedido;
import com.gpanta.apiRestaurant.model.MenuItem;
import com.gpanta.apiRestaurant.model.Mesa;
import com.gpanta.apiRestaurant.model.MetodoPago;
import com.gpanta.apiRestaurant.model.Pedido;
import com.gpanta.apiRestaurant.model.PedidoDetalle;
import com.gpanta.apiRestaurant.model.TipoPedido;
import com.gpanta.apiRestaurant.model.Usuario;
import com.gpanta.apiRestaurant.repository.MenuItemRepository;
import com.gpanta.apiRestaurant.repository.MesaRepository;
import com.gpanta.apiRestaurant.repository.PedidoDetalleRepository;
import com.gpanta.apiRestaurant.repository.PedidoRepository;
import com.gpanta.apiRestaurant.repository.UsuarioRepository;

import com.gpanta.apiRestaurant.exception.BusinessException;
import jakarta.transaction.Transactional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PedidoService {

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private PedidoDetalleRepository detalleRepository;

    @Autowired
    private MesaRepository mesaRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;


    @Transactional
    public Pedido crearPedido(CrearPedidoRequest request, String emailMozo) {

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new BusinessException("No se puede crear un pedido sin items");
        }

        TipoPedido tipo = request.getTipoPedido() != null
                ? request.getTipoPedido()
                : (request.getMesaId() != null ? TipoPedido.MESA : TipoPedido.PARA_LLEVAR);

        Mesa mesa = null;
        String nombreCliente = null;

        if (tipo == TipoPedido.PARA_LLEVAR) {
            if (request.getNombreCliente() == null || request.getNombreCliente().isBlank()) {
                throw new BusinessException("Ingresa el nombre del cliente para el pedido para llevar");
            }
            nombreCliente = request.getNombreCliente().trim();
        } else {
            if (request.getMesaId() == null) {
                throw new BusinessException("Debes indicar una mesa para el pedido");
            }
            // Bloqueo pesimista sobre la mesa para evitar pedidos duplicados si 2 mozos pulsan a la vez
            mesa = mesaRepository.findByIdForUpdate(request.getMesaId())
                    .orElseThrow(() -> new BusinessException("Mesa no encontrada"));

            if (mesa.getEstado() != EstadoMesa.LIBRE && mesa.getEstado() != EstadoMesa.RESERVADA) {
                throw new BusinessException("La mesa ya está ocupada");
            }

            if (pedidoActivoPorMesa(mesa.getId()) != null) {
                throw new BusinessException("La mesa ya tiene un pedido activo");
            }

            mesa.setEstado(EstadoMesa.OCUPADA);
            mesaRepository.save(mesa);
        }

        Usuario mozo = (emailMozo != null && !emailMozo.isBlank())
                ? usuarioRepository.findByEmail(emailMozo).orElse(null)
                : null;

        Pedido pedido = new Pedido();
        pedido.setMesa(mesa);
        pedido.setMozo(mozo);
        pedido.setTipoPedido(tipo);
        pedido.setNombreCliente(nombreCliente);
        pedido.setFecha(LocalDateTime.now());
        pedido.setEstado(EstadoPedido.PENDIENTE);
        pedido.setTotal(0);

        pedido = pedidoRepository.save(pedido);

        double total = 0;

        for (ItemPedidoDTO item : request.getItems()) {

            MenuItem menu = menuItemRepository.findById(item.getMenuItemId())
                    .orElseThrow(() -> new RuntimeException("Plato no encontrado"));

            if (!menu.isDisponible()) {
                throw new BusinessException("El plato " + menu.getNombre() + " no está disponible");
            }

            if (item.getCantidad() <= 0) {
                throw new BusinessException("Cantidad inválida");
            }

            PedidoDetalle detalle = new PedidoDetalle();
            detalle.setPedido(pedido);
            detalle.setMenuItem(menu);
            detalle.setCantidad(item.getCantidad());
            detalle.setPrecio(menu.getPrecio());
            detalle.setEstado(EstadoPedido.PENDIENTE);
            detalle.setNotas(item.getNotas());

            total += menu.getPrecio() * item.getCantidad();
            detalleRepository.save(detalle);
        }

        pedido.setTotal(total);
        pedido.setEstado(EstadoPedido.PENDIENTE);

        return pedidoRepository.save(pedido);
    }


    public List<Pedido> pedidosPorEstado(EstadoPedido estado) {
        return pedidoRepository.findByEstado(estado);
    }

    public List<Pedido> pedidosParaLlevarActivos() {
        return pedidoRepository.findByTipoPedidoAndEstadoInOrderByFechaDesc(
                TipoPedido.PARA_LLEVAR,
                List.of(EstadoPedido.PENDIENTE, EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO)
        );
    }

    public List<Pedido> boletasPorRango(LocalDate fechaInicio, LocalDate fechaFin) {
        LocalDate inicio = fechaInicio != null ? fechaInicio : LocalDate.now();
        LocalDate fin = fechaFin != null ? fechaFin : inicio;
        return pedidoRepository.boletasEnRango(
                inicio.atStartOfDay(),
                fin.atTime(23, 59, 59, 999_999_999),
                EstadoPedido.CERRADO
        );
    }

    public List<Pedido> pedidosEntregadosCocinaHoy() {
        LocalDateTime inicioHoy = LocalDate.now().atStartOfDay();
        return pedidoRepository.findByEstadoInAndFechaGreaterThanEqualOrderByFechaDesc(
                List.of(EstadoPedido.LISTO, EstadoPedido.ENTREGADO, EstadoPedido.CERRADO),
                inicioHoy
        );
    }

    public List<Pedido> pedidosCanceladosCocinaHoy() {
        LocalDateTime inicioHoy = LocalDate.now().atStartOfDay();
        List<Pedido> pedidosCancelados = pedidoRepository.findByEstadoInAndFechaGreaterThanEqualOrderByFechaDesc(
                List.of(EstadoPedido.CANCELADO),
                inicioHoy
        );
        List<Pedido> conPlatosCancelados = detalleRepository.findPedidosConDetallesEnEstadoDesde(
                EstadoPedido.CANCELADO,
                inicioHoy
        );

        Map<Long, Pedido> combinados = new LinkedHashMap<>();
        pedidosCancelados.forEach(p -> combinados.put(p.getId(), p));
        conPlatosCancelados.forEach(p -> combinados.putIfAbsent(p.getId(), p));

        List<Pedido> resultado = new ArrayList<>(combinados.values());
        resultado.sort(Comparator.comparing(Pedido::getFecha, Comparator.nullsLast(Comparator.reverseOrder())));
        return resultado;
    }

    @Transactional
    public Pedido cambiarEstado(Long id, EstadoPedido estado) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Pedido no encontrado"));

        List<PedidoDetalle> items = detalleRepository.findByPedidoId(id);

        if (estado == EstadoPedido.EN_PREPARACION) {
            boolean hayPendientes = false;
            for (PedidoDetalle i : items) {
                if (i.getEstado() == EstadoPedido.PENDIENTE) {
                    i.setEstado(EstadoPedido.EN_PREPARACION);
                    detalleRepository.save(i);
                    hayPendientes = true;
                }
            }
            if (!hayPendientes && pedido.getEstado() != EstadoPedido.EN_PREPARACION) {
                throw new BusinessException("No hay platos nuevos pendientes para enviar a cocina");
            }
            pedido.setEstado(EstadoPedido.EN_PREPARACION);
        } else if (estado == EstadoPedido.LISTO) {
            for (PedidoDetalle i : items) {
                if (i.getEstado() == EstadoPedido.EN_PREPARACION) {
                    i.setEstado(EstadoPedido.LISTO);
                    detalleRepository.save(i);
                }
            }
            pedido.setEstado(EstadoPedido.LISTO);
        } else {
            pedido.setEstado(estado);
            items.forEach(i -> {
                i.setEstado(estado);
                detalleRepository.save(i);
            });
        }

        return pedidoRepository.save(pedido);
    }



    public Pedido pedidoActivoPorMesa(Long mesaId) {

        List<EstadoPedido> estadosActivos = List.of(
                EstadoPedido.PENDIENTE,
                EstadoPedido.EN_PREPARACION,
                EstadoPedido.LISTO
        );

        return pedidoRepository
                .findByMesaIdAndEstadoIn(mesaId, estadosActivos)
                .stream()
                .findFirst()
                .orElse(null);
    }


    @Transactional
    public Pedido agregarItem(Long pedidoId, Long menuItemId, int cantidad) {
        return agregarItem(pedidoId, menuItemId, cantidad, null);
    }

    @Transactional
    public Pedido agregarItem(Long pedidoId, Long menuItemId, int cantidad, String notas) {

        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new BusinessException("Pedido no encontrado"));

        if (pedido.getEstado() == EstadoPedido.CERRADO || pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new BusinessException("El pedido ya está cerrado o cancelado");
        }

        MenuItem menu = menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> new BusinessException("Plato no encontrado"));

        if (!menu.isDisponible()) {
            throw new BusinessException("El plato no está disponible");
        }

        // Solo agrupar con items PENDIENTES (aún no enviados a cocina)
        PedidoDetalle detalle = detalleRepository
                .findByPedidoIdAndMenuItemIdAndEstado(pedidoId, menuItemId, EstadoPedido.PENDIENTE)
                .stream()
                .findFirst()
                .orElse(null);

        if (detalle == null) {
            if (cantidad <= 0) {
                throw new BusinessException("Solo se pueden quitar platos que aún no fueron enviados a cocina");
            }
            detalle = new PedidoDetalle();
            detalle.setPedido(pedido);
            detalle.setMenuItem(menu);
            detalle.setCantidad(cantidad);
            detalle.setPrecio(menu.getPrecio());
            detalle.setEstado(EstadoPedido.PENDIENTE);
            detalle.setNotas(notas);
            detalleRepository.save(detalle);
        } else {
            detalle.setCantidad(detalle.getCantidad() + cantidad);
            if (notas != null && !notas.isBlank()) {
                detalle.setNotas(notas);
            }
            if (detalle.getCantidad() <= 0) {
                detalleRepository.delete(detalle);
                detalleRepository.flush();

                // Si el pedido nunca se envió a cocina y quedó vacío, eliminarlo y liberar la mesa si aplica
                List<PedidoDetalle> restantes = detalleRepository.findByPedidoId(pedidoId);
                if (restantes.isEmpty() && pedido.getEstado() == EstadoPedido.PENDIENTE) {
                    Mesa mesa = pedido.getMesa();
                    if (mesa != null) {
                        mesa.setEstado(EstadoMesa.LIBRE);
                        mesaRepository.save(mesa);
                    }
                    pedidoRepository.delete(pedido);
                    return null;
                }
            } else {
                detalle.setEstado(EstadoPedido.PENDIENTE);
                detalleRepository.save(detalle);
            }
        }

        recalcularTotal(pedido);

        return pedido;
    }

    @Transactional
    public PedidoDetalle actualizarNotas(Long detalleId, String notas) {
        PedidoDetalle detalle = detalleRepository.findById(detalleId)
                .orElseThrow(() -> new BusinessException("Detalle no encontrado"));
        detalle.setNotas(notas);
        return detalleRepository.save(detalle);
    }

    public List<PedidoDetalle> detallesListosParaServir() {
        return detalleRepository.findDetallesListosDePedidosActivos(
                List.of(EstadoPedido.PENDIENTE, EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO)
        );
    }

    @Transactional
    public PedidoDetalle cambiarEstadoDetalle(Long detalleId, EstadoPedido estado, boolean puedeMarcarListoCocina) {
        PedidoDetalle detalle = detalleRepository.findById(detalleId)
                .orElseThrow(() -> new BusinessException("Detalle no encontrado"));

        if (detalle.getEstado() == EstadoPedido.CANCELADO) {
            throw new BusinessException("El plato está cancelado");
        }

        if (estado == EstadoPedido.ENTREGADO) {
            if (detalle.getEstado() != EstadoPedido.LISTO) {
                throw new BusinessException("Solo se puede marcar como servido un plato que ya está listo");
            }
        } else if (!puedeMarcarListoCocina) {
            throw new BusinessException("No tienes permisos para cambiar el estado de cocina de este plato");
        }

        detalle.setEstado(estado);
        detalleRepository.save(detalle);

        if (estado == EstadoPedido.LISTO) {
            Pedido pedido = detalle.getPedido();
            List<PedidoDetalle> items = detalleRepository.findByPedidoId(pedido.getId());
            boolean quedanEnPreparacion = items.stream()
                    .anyMatch(i -> i.getEstado() == EstadoPedido.EN_PREPARACION);

            if (!quedanEnPreparacion && pedido.getEstado() == EstadoPedido.EN_PREPARACION) {
                pedido.setEstado(EstadoPedido.LISTO);
                pedidoRepository.save(pedido);
            }
        }

        return detalle;
    }


    private void recalcularTotal(Pedido pedido) {
        List<PedidoDetalle> items = detalleRepository.findByPedidoId(pedido.getId());

        double total = items.stream()
                .filter(i -> i.getEstado() != EstadoPedido.CANCELADO)
                .mapToDouble(i -> i.getPrecio() * i.getCantidad())
                .sum();

        pedido.setTotal(total);
        pedidoRepository.save(pedido);
    }


    public List<ItemPedidoDTO> listarPorPedido(Long pedidoId) {
        return detalleRepository.findByPedidoId(pedidoId)
                .stream()
                .map(detalle -> {
                    ItemPedidoDTO dto = new ItemPedidoDTO();
                    dto.setMenuItemId(detalle.getMenuItem().getId());
                    dto.setCantidad(detalle.getCantidad());
                    dto.setNotas(detalle.getNotas());
                    return dto;
                })
                .toList();
    }


    @Transactional
    public Pedido cerrarPedido(Long pedidoId) {
        return cerrarPedido(pedidoId, MetodoPago.EFECTIVO);
    }

    @Transactional
    public Pedido cerrarPedido(Long pedidoId, MetodoPago metodoPago) {

        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new BusinessException("Pedido no encontrado"));

        if (pedido.getEstado() == EstadoPedido.CERRADO) {
            throw new BusinessException("El pedido ya está cerrado");
        }

        if (pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new BusinessException("El pedido está cancelado");
        }

        List<PedidoDetalle> items = detalleRepository.findByPedidoId(pedidoId).stream()
                .filter(i -> i.getEstado() != EstadoPedido.CANCELADO)
                .toList();
        if (items.isEmpty()) {
            throw new BusinessException("No se puede cerrar un pedido sin platos");
        }

        boolean hayEnCocina = items.stream()
                .anyMatch(i -> i.getEstado() == EstadoPedido.EN_PREPARACION);
        if (hayEnCocina) {
            throw new BusinessException("No se puede cobrar: aún hay platos en preparación en cocina");
        }

        boolean hayPendientes = items.stream()
                .anyMatch(i -> i.getEstado() == EstadoPedido.PENDIENTE);
        if (hayPendientes) {
            throw new BusinessException("No se puede cobrar: hay platos nuevos sin enviar a cocina. Envíalos o quítalos primero.");
        }

        recalcularTotal(pedido);
        pedido.setEstado(EstadoPedido.CERRADO);
        pedido.setMetodoPago(metodoPago != null ? metodoPago : MetodoPago.EFECTIVO);
        pedido.setFechaCierre(LocalDateTime.now());

        Mesa mesa = pedido.getMesa();
        if (mesa != null) {
            mesa.setEstado(EstadoMesa.LIBRE);
            mesaRepository.save(mesa);
        }

        return pedidoRepository.save(pedido);
    }

    @Transactional
    public Pedido cancelarPedido(Long pedidoId, boolean esAdmin) {

        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new BusinessException("Pedido no encontrado"));

        if (pedido.getEstado() == EstadoPedido.CERRADO) {
            throw new BusinessException("No se puede cancelar un pedido que ya fue cobrado");
        }

        if (pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new BusinessException("El pedido ya está cancelado");
        }

        List<PedidoDetalle> items = detalleRepository.findByPedidoId(pedidoId);
        boolean yaEnviadoACocina = items.stream().anyMatch(
                i -> i.getEstado() == EstadoPedido.EN_PREPARACION
                        || i.getEstado() == EstadoPedido.LISTO
                        || i.getEstado() == EstadoPedido.ENTREGADO
        );

        if (yaEnviadoACocina && !esAdmin) {
            throw new BusinessException("Solo un administrador puede anular un pedido que ya fue enviado a cocina");
        }

        pedido.setEstado(EstadoPedido.CANCELADO);
        for (PedidoDetalle item : items) {
            if (item.getEstado() != EstadoPedido.CANCELADO) {
                item.setEstado(EstadoPedido.CANCELADO);
                detalleRepository.save(item);
            }
        }

        Mesa mesa = pedido.getMesa();
        if (mesa != null) {
            mesa.setEstado(EstadoMesa.LIBRE);
            mesaRepository.save(mesa);
        }

        return pedidoRepository.save(pedido);
    }

    @Transactional
    public Pedido cancelarDetalle(Long detalleId, int cantidad, boolean esAdmin) {
        PedidoDetalle detalle = detalleRepository.findById(detalleId)
                .orElseThrow(() -> new BusinessException("Plato no encontrado en el pedido"));

        Pedido pedido = detalle.getPedido();

        if (pedido.getEstado() == EstadoPedido.CERRADO || pedido.getEstado() == EstadoPedido.CANCELADO) {
            throw new BusinessException("No se pueden modificar platos de un pedido cerrado o cancelado");
        }

        if (detalle.getEstado() == EstadoPedido.CANCELADO) {
            throw new BusinessException("Este plato ya fue cancelado");
        }

        if ((detalle.getEstado() == EstadoPedido.LISTO || detalle.getEstado() == EstadoPedido.ENTREGADO) && !esAdmin) {
            throw new BusinessException("Solo un administrador puede anular un plato que ya está listo");
        }

        if (detalle.getEstado() == EstadoPedido.PENDIENTE) {
            // Nunca llegó a cocina: eliminar o restar directamente
            if (cantidad <= 0 || cantidad >= detalle.getCantidad()) {
                detalleRepository.delete(detalle);
            } else {
                detalle.setCantidad(detalle.getCantidad() - cantidad);
                detalleRepository.save(detalle);
            }
        } else {
            // Ya fue enviado a cocina o marcado listo: conservar registro en estado CANCELADO para historial KDS
            if (cantidad <= 0 || cantidad >= detalle.getCantidad()) {
                detalle.setEstado(EstadoPedido.CANCELADO);
                detalleRepository.save(detalle);
            } else {
                detalle.setCantidad(detalle.getCantidad() - cantidad);
                detalleRepository.save(detalle);

                PedidoDetalle cancelado = new PedidoDetalle();
                cancelado.setPedido(pedido);
                cancelado.setMenuItem(detalle.getMenuItem());
                cancelado.setCantidad(cantidad);
                cancelado.setPrecio(detalle.getPrecio());
                cancelado.setEstado(EstadoPedido.CANCELADO);
                cancelado.setNotas(detalle.getNotas());
                detalleRepository.save(cancelado);
            }
        }
        detalleRepository.flush();

        List<PedidoDetalle> restantesActivos = detalleRepository.findByPedidoId(pedido.getId()).stream()
                .filter(i -> i.getEstado() != EstadoPedido.CANCELADO)
                .toList();

        if (restantesActivos.isEmpty()) {
            Mesa mesa = pedido.getMesa();
            if (mesa != null) {
                mesa.setEstado(EstadoMesa.LIBRE);
                mesaRepository.save(mesa);
            }

            if (pedido.getEstado() == EstadoPedido.PENDIENTE) {
                pedidoRepository.delete(pedido);
            } else {
                pedido.setTotal(0);
                pedido.setEstado(EstadoPedido.CANCELADO);
                pedidoRepository.save(pedido);
            }
            return null;
        }

        boolean hayEnCocina = restantesActivos.stream()
                .anyMatch(i -> i.getEstado() == EstadoPedido.EN_PREPARACION);
        boolean hayListos = restantesActivos.stream()
                .anyMatch(i -> i.getEstado() == EstadoPedido.LISTO || i.getEstado() == EstadoPedido.ENTREGADO);

        if (hayEnCocina) {
            pedido.setEstado(EstadoPedido.EN_PREPARACION);
        } else if (hayListos) {
            pedido.setEstado(EstadoPedido.LISTO);
        } else {
            pedido.setEstado(EstadoPedido.PENDIENTE);
        }

        recalcularTotal(pedido);
        return pedido;
    }
}


