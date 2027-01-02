package com.gpanta.apiRestaurant.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import lombok.Data;

@Entity
@Data
public class CierreCaja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime fechaApertura;

    private LocalDateTime fechaCierre;

    @Column(length = 20)
    private String estado; // ABIERTA, CERRADA

    @ManyToOne
    private Usuario usuarioApertura;

    @ManyToOne
    private Usuario usuarioCierre;

    private double montoInicial;

    private double totalEfectivoSistema;

    private double totalTarjetaSistema;

    private double totalYapePlinSistema;

    private double totalVentasSistema;

    private int cantidadPedidos;

    private double efectivoEsperado;

    private double efectivoContado;

    private double diferenciaEfectivo;

    @Column(length = 500)
    private String observaciones;
}
