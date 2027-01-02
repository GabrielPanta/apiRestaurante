package com.gpanta.apiRestaurant.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.gpanta.apiRestaurant.dto.CerrarCajaRequest;
import com.gpanta.apiRestaurant.exception.BusinessException;
import com.gpanta.apiRestaurant.model.CierreCaja;
import com.gpanta.apiRestaurant.model.EstadoPedido;
import com.gpanta.apiRestaurant.model.MetodoPago;
import com.gpanta.apiRestaurant.model.Pedido;
import com.gpanta.apiRestaurant.model.Usuario;
import com.gpanta.apiRestaurant.repository.CierreCajaRepository;
import com.gpanta.apiRestaurant.repository.PedidoRepository;
import com.gpanta.apiRestaurant.repository.UsuarioRepository;

import jakarta.transaction.Transactional;

@Service
public class CajaService {

    @Autowired
    private CierreCajaRepository cierreCajaRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    public Map<String, Object> obtenerResumenActual() {
        CierreCaja cajaAbierta = cierreCajaRepository
                .findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA")
                .orElse(null);

        LocalDateTime desde = resolverInicioTurno(cajaAbierta);
        LocalDateTime ahora = LocalDateTime.now();
        double montoInicial = cajaAbierta != null ? cajaAbierta.getMontoInicial() : 0.0;

        List<Pedido> boletas = pedidoRepository.boletasEnRango(desde, ahora, EstadoPedido.CERRADO);

        double totalEfectivo = 0.0;
        double totalTarjeta = 0.0;
        double totalYapePlin = 0.0;

        for (Pedido p : boletas) {
            MetodoPago mp = p.getMetodoPago() != null ? p.getMetodoPago() : MetodoPago.EFECTIVO;
            if (mp == MetodoPago.TARJETA) {
                totalTarjeta += p.getTotal();
            } else if (mp == MetodoPago.YAPE_PLIN) {
                totalYapePlin += p.getTotal();
            } else {
                totalEfectivo += p.getTotal();
            }
        }

        double totalVentas = totalEfectivo + totalTarjeta + totalYapePlin;
        double efectivoEsperado = montoInicial + totalEfectivo;
        int pedidosPorCobrar = pedidoRepository.findByEstado(EstadoPedido.LISTO).size();
        int pedidosEnCocina = pedidoRepository.findByEstado(EstadoPedido.EN_PREPARACION).size();

        Map<String, Object> resumen = new HashMap<>();
        resumen.put("cajaAbierta", cajaAbierta != null);
        resumen.put("cierreId", cajaAbierta != null ? cajaAbierta.getId() : null);
        resumen.put("usuarioApertura", cajaAbierta != null && cajaAbierta.getUsuarioApertura() != null
                ? cajaAbierta.getUsuarioApertura().getNombre()
                : null);
        resumen.put("fechaInicio", desde);
        resumen.put("montoInicial", montoInicial);
        resumen.put("totalEfectivo", totalEfectivo);
        resumen.put("totalTarjeta", totalTarjeta);
        resumen.put("totalYapePlin", totalYapePlin);
        resumen.put("totalVentas", totalVentas);
        resumen.put("cantidadPedidos", boletas.size());
        resumen.put("efectivoEsperado", efectivoEsperado);
        resumen.put("pedidosPorCobrar", pedidosPorCobrar);
        resumen.put("pedidosEnCocina", pedidosEnCocina);
        return resumen;
    }

    @Transactional
    public CierreCaja abrirCaja(double montoInicial, String emailUsuario) {
        if (montoInicial < 0) {
            throw new BusinessException("El monto inicial no puede ser negativo");
        }

        if (cierreCajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA").isPresent()) {
            throw new BusinessException("Ya existe una caja abierta en curso");
        }

        Usuario usuario = usuarioRepository.findByEmail(emailUsuario).orElse(null);

        CierreCaja caja = new CierreCaja();
        caja.setEstado("ABIERTA");
        caja.setFechaApertura(LocalDateTime.now());
        caja.setMontoInicial(montoInicial);
        caja.setUsuarioApertura(usuario);
        return cierreCajaRepository.save(caja);
    }

    @Transactional
    public CierreCaja cerrarCaja(CerrarCajaRequest request, String emailUsuario) {
        if (request == null || request.getEfectivoContado() < 0) {
            throw new BusinessException("Ingresa un monto válido de efectivo contado");
        }

        CierreCaja caja = cierreCajaRepository
                .findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA")
                .orElse(null);

        LocalDateTime desde = resolverInicioTurno(caja);
        LocalDateTime ahora = LocalDateTime.now();
        Usuario usuario = usuarioRepository.findByEmail(emailUsuario).orElse(null);

        if (caja == null) {
            caja = new CierreCaja();
            caja.setFechaApertura(desde);
            caja.setUsuarioApertura(usuario);
            double inicial = request.getMontoInicial() != null && request.getMontoInicial() >= 0
                    ? request.getMontoInicial()
                    : 0.0;
            caja.setMontoInicial(inicial);
        }

        List<Pedido> boletas = pedidoRepository.boletasEnRango(desde, ahora, EstadoPedido.CERRADO);

        double totalEfectivo = 0.0;
        double totalTarjeta = 0.0;
        double totalYapePlin = 0.0;

        for (Pedido p : boletas) {
            MetodoPago mp = p.getMetodoPago() != null ? p.getMetodoPago() : MetodoPago.EFECTIVO;
            if (mp == MetodoPago.TARJETA) {
                totalTarjeta += p.getTotal();
            } else if (mp == MetodoPago.YAPE_PLIN) {
                totalYapePlin += p.getTotal();
            } else {
                totalEfectivo += p.getTotal();
            }
        }

        double totalVentas = totalEfectivo + totalTarjeta + totalYapePlin;
        double efectivoEsperado = caja.getMontoInicial() + totalEfectivo;
        double diferencia = Math.round((request.getEfectivoContado() - efectivoEsperado) * 100.0) / 100.0;

        caja.setEstado("CERRADA");
        caja.setFechaCierre(ahora);
        caja.setUsuarioCierre(usuario);
        caja.setTotalEfectivoSistema(totalEfectivo);
        caja.setTotalTarjetaSistema(totalTarjeta);
        caja.setTotalYapePlinSistema(totalYapePlin);
        caja.setTotalVentasSistema(totalVentas);
        caja.setCantidadPedidos(boletas.size());
        caja.setEfectivoEsperado(efectivoEsperado);
        caja.setEfectivoContado(request.getEfectivoContado());
        caja.setDiferenciaEfectivo(diferencia);
        caja.setObservaciones(request.getObservaciones() != null ? request.getObservaciones().trim() : null);

        return cierreCajaRepository.save(caja);
    }

    public List<CierreCaja> historialCierres() {
        return cierreCajaRepository.findTop30ByEstadoOrderByFechaCierreDesc("CERRADA");
    }

    private LocalDateTime resolverInicioTurno(CierreCaja cajaAbierta) {
        if (cajaAbierta != null && cajaAbierta.getFechaApertura() != null) {
            return cajaAbierta.getFechaApertura();
        }
        LocalDateTime inicioHoy = LocalDate.now().atStartOfDay();
        CierreCaja ultimoCierre = cierreCajaRepository
                .findFirstByEstadoOrderByFechaCierreDesc("CERRADA")
                .orElse(null);

        if (ultimoCierre != null && ultimoCierre.getFechaCierre() != null
                && ultimoCierre.getFechaCierre().isAfter(inicioHoy)) {
            return ultimoCierre.getFechaCierre();
        }
        return inicioHoy;
    }
}
