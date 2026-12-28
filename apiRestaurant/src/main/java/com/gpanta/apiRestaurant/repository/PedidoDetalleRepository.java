package com.gpanta.apiRestaurant.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.gpanta.apiRestaurant.model.EstadoPedido;
import com.gpanta.apiRestaurant.model.Pedido;
import com.gpanta.apiRestaurant.model.PedidoDetalle;

public interface PedidoDetalleRepository extends JpaRepository<PedidoDetalle, Long> {
    List<PedidoDetalle> findByPedidoId(Long pedidoId);
    Optional<PedidoDetalle> findByPedidoIdAndMenuItemId(Long pedidoId, Long menuItemId);
    List<PedidoDetalle> findByPedidoIdAndMenuItemIdAndEstado(Long pedidoId, Long menuItemId, EstadoPedido estado);
    boolean existsByMenuItemId(Long menuItemId);

    @Query("""
            SELECT DISTINCT pd.pedido
            FROM PedidoDetalle pd
            WHERE pd.estado = :estado AND pd.pedido.fecha >= :desde
            ORDER BY pd.pedido.fecha DESC
            """)
    List<Pedido> findPedidosConDetallesEnEstadoDesde(@Param("estado") EstadoPedido estado, @Param("desde") java.time.LocalDateTime desde);

    @Query("""
            SELECT pd
            FROM PedidoDetalle pd
            WHERE pd.estado = com.gpanta.apiRestaurant.model.EstadoPedido.LISTO
              AND pd.pedido.estado IN :estadosPedido
            ORDER BY pd.pedido.fecha ASC, pd.id ASC
            """)
    List<PedidoDetalle> findDetallesListosDePedidosActivos(@Param("estadosPedido") List<EstadoPedido> estadosPedido);
    
    @Query("""
            SELECT pd.menuItem.nombre, SUM(pd.cantidad)
            FROM PedidoDetalle pd
            WHERE pd.pedido.estado = :estado
              AND pd.estado <> com.gpanta.apiRestaurant.model.EstadoPedido.CANCELADO
            GROUP BY pd.menuItem.nombre
            ORDER BY SUM(pd.cantidad) DESC
            """)
    List<Object[]> productosMasVendidos(@Param("estado") EstadoPedido estado);

    @Query("""
            SELECT pd.menuItem.nombre, SUM(pd.cantidad)
            FROM PedidoDetalle pd
            WHERE pd.pedido.fecha >= :inicio AND pd.pedido.fecha <= :fin AND pd.pedido.estado = :estado
              AND pd.estado <> com.gpanta.apiRestaurant.model.EstadoPedido.CANCELADO
            GROUP BY pd.menuItem.nombre
            ORDER BY SUM(pd.cantidad) DESC
            """)
    List<Object[]> productosMasVendidosEnRango(@Param("inicio") java.time.LocalDateTime inicio, @Param("fin") java.time.LocalDateTime fin, @Param("estado") EstadoPedido estado);
}
