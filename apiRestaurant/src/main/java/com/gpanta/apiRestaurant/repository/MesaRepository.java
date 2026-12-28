package com.gpanta.apiRestaurant.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.gpanta.apiRestaurant.model.Mesa;

public interface MesaRepository extends JpaRepository<Mesa, Long> {
    boolean existsByNumero(int numero);

    @Query(value = "SELECT * FROM mesa WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Mesa> findByIdForUpdate(@Param("id") Long id);
}


