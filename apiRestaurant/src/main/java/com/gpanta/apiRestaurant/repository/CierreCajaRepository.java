package com.gpanta.apiRestaurant.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gpanta.apiRestaurant.model.CierreCaja;

public interface CierreCajaRepository extends JpaRepository<CierreCaja, Long> {
    Optional<CierreCaja> findFirstByEstadoOrderByFechaAperturaDesc(String estado);
    Optional<CierreCaja> findFirstByEstadoOrderByFechaCierreDesc(String estado);
    List<CierreCaja> findTop30ByEstadoOrderByFechaCierreDesc(String estado);
}
