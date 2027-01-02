package com.gpanta.apiRestaurant.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.gpanta.apiRestaurant.dto.CerrarCajaRequest;
import com.gpanta.apiRestaurant.model.CierreCaja;
import com.gpanta.apiRestaurant.service.CajaService;

@RestController
@RequestMapping("/caja")
@PreAuthorize("hasAnyRole('CAJERO','ADMIN')")
public class CajaController {

    @Autowired
    private CajaService cajaService;

    @GetMapping("/resumen-actual")
    public Map<String, Object> resumenActual() {
        return cajaService.obtenerResumenActual();
    }

    @PostMapping("/abrir")
    public CierreCaja abrirCaja(
            @RequestParam(defaultValue = "0") double montoInicial,
            Authentication authentication) {
        return cajaService.abrirCaja(montoInicial, authentication.getName());
    }

    @PostMapping("/cerrar")
    public CierreCaja cerrarCaja(
            @RequestBody CerrarCajaRequest request,
            Authentication authentication) {
        return cajaService.cerrarCaja(request, authentication.getName());
    }

    @GetMapping("/historial")
    public List<CierreCaja> historial() {
        return cajaService.historialCierres();
    }
}
