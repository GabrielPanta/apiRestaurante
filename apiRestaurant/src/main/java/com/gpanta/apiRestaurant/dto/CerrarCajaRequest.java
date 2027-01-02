package com.gpanta.apiRestaurant.dto;

import lombok.Data;

@Data
public class CerrarCajaRequest {
    private double efectivoContado;
    private Double montoInicial;
    private String observaciones;
}
