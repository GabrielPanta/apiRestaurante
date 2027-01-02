package com.gpanta.apiRestaurant.controller;

import com.gpanta.apiRestaurant.dto.CrearPedidoRequest;
import com.gpanta.apiRestaurant.model.EstadoPedido;
import com.gpanta.apiRestaurant.model.MetodoPago;
import com.gpanta.apiRestaurant.model.Pedido;
import com.gpanta.apiRestaurant.model.PedidoDetalle;
import com.gpanta.apiRestaurant.repository.PedidoDetalleRepository;
import com.gpanta.apiRestaurant.service.PedidoService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/pedidos")
public class PedidoController {

    private final PedidoService pedidoService;
    private final PedidoDetalleRepository pedidoDetalleRepository;

    
    public PedidoController(PedidoService pedidoService, PedidoDetalleRepository pedidoDetalleRepository) {
        this.pedidoService = pedidoService;
        this.pedidoDetalleRepository = pedidoDetalleRepository;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','CAJERO')")
    public Pedido crear(@RequestBody CrearPedidoRequest request, Authentication authentication) {
        String email = authentication != null ? authentication.getName() : null;
        return pedidoService.crearPedido(request, email);
    }

    @GetMapping("/para-llevar/activos")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','CAJERO')")
    public List<Pedido> pedidosParaLlevarActivos() {
        return pedidoService.pedidosParaLlevarActivos();
    }

    @GetMapping("/cocina")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','COCINA')")
    public List<Pedido> pedidosCocina() {
        return pedidoService.pedidosPorEstado(EstadoPedido.EN_PREPARACION);
    }

    @GetMapping("/cocina/entregados")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','COCINA')")
    public List<Pedido> pedidosEntregadosCocina() {
        return pedidoService.pedidosEntregadosCocinaHoy();
    }

    @GetMapping("/cocina/cancelados")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','COCINA')")
    public List<Pedido> pedidosCanceladosCocina() {
        return pedidoService.pedidosCanceladosCocinaHoy();
    }

    @PutMapping("/{id}/estado")
    @PreAuthorize("hasAnyRole('MOZO','COCINA','CAJERO','ADMIN')")
    public Pedido cambiarEstado(@PathVariable Long id,
                                @RequestParam EstadoPedido estado) {
        return pedidoService.cambiarEstado(id, estado);
    }

    @GetMapping("/mesa/{mesaId}/activo")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN')")
    public Pedido pedidoActivo(@PathVariable Long mesaId) {
        return pedidoService.pedidoActivoPorMesa(mesaId);
    }

    @PostMapping("/{pedidoId}/items")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','CAJERO')")
    public Pedido agregarItem(
            @PathVariable Long pedidoId,
            @RequestParam Long menuItemId,
            @RequestParam int cantidad,
            @RequestParam(required = false) String notas) {

        return pedidoService.agregarItem(pedidoId, menuItemId, cantidad, notas);
    }

    @PutMapping("/detalles/{detalleId}/notas")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','CAJERO')")
    public PedidoDetalle actualizarNotas(
            @PathVariable Long detalleId,
            @RequestBody(required = false) String notas) {
        return pedidoService.actualizarNotas(detalleId, notas != null ? notas.trim() : "");
    }

    @GetMapping("/detalles/listos")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','COCINA','CAJERO')")
    public List<PedidoDetalle> detallesListos() {
        return pedidoService.detallesListosParaServir();
    }

    @PutMapping("/detalles/{detalleId}/estado")
    @PreAuthorize("hasAnyRole('COCINA','ADMIN','MOZO','CAJERO')")
    public PedidoDetalle cambiarEstadoDetalle(
            @PathVariable Long detalleId,
            @RequestParam EstadoPedido estado,
            Authentication authentication) {
        boolean puedeMarcarListoCocina = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_COCINA".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        return pedidoService.cambiarEstadoDetalle(detalleId, estado, puedeMarcarListoCocina);
    }

    @DeleteMapping("/detalles/{detalleId}")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','CAJERO')")
    public Pedido cancelarDetalle(
            @PathVariable Long detalleId,
            @RequestParam(defaultValue = "1") int cantidad,
            Authentication authentication) {
        boolean esAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return pedidoService.cancelarDetalle(detalleId, cantidad, esAdmin);
    }

    @GetMapping("/{pedidoId}/items")
    public List<PedidoDetalle> listarItems(@PathVariable Long pedidoId) {
        return pedidoDetalleRepository.findByPedidoId(pedidoId);
    }

    @GetMapping("/{pedidoId}/detalles")
    @PreAuthorize("hasAnyRole('COCINA','ADMIN','MOZO','CAJERO')")
    public List<PedidoDetalle> detalles(@PathVariable Long pedidoId) {
        return pedidoDetalleRepository.findByPedidoId(pedidoId);
    }

    @PutMapping("/{id}/cerrar")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','COCINA','CAJERO')")
    public Pedido cerrarPedido(
            @PathVariable Long id,
            @RequestParam(required = false) MetodoPago metodoPago) {
        return pedidoService.cerrarPedido(id, metodoPago);
    }

    @GetMapping("/boletas")
    @PreAuthorize("hasAnyRole('CAJERO','ADMIN')")
    public List<Pedido> boletas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return pedidoService.boletasPorRango(inicio, fin);
    }

    @PutMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('MOZO','ADMIN','CAJERO')")
    public Pedido cancelarPedido(@PathVariable Long id, Authentication authentication) {
        boolean esAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return pedidoService.cancelarPedido(id, esAdmin);
    }

    @GetMapping("/estado/{estado}")
    public List<Pedido> porEstado(@PathVariable EstadoPedido estado) {
        return pedidoService.pedidosPorEstado(estado);
    }


}

