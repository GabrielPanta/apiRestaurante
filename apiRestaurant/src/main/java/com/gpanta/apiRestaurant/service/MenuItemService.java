package com.gpanta.apiRestaurant.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.gpanta.apiRestaurant.exception.BusinessException;
import com.gpanta.apiRestaurant.model.MenuItem;
import com.gpanta.apiRestaurant.repository.MenuItemRepository;
import com.gpanta.apiRestaurant.repository.PedidoDetalleRepository;

@Service
public class MenuItemService {
    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private PedidoDetalleRepository pedidoDetalleRepository;

    public MenuItem crear(MenuItem item) {
        item.setDisponible(true);
        return menuItemRepository.save(item);
    }

    public List<MenuItem> listarTodos() {
        return menuItemRepository.findAll();
    }

    public List<MenuItem> listarDisponibles() {
        return menuItemRepository.findByDisponibleTrue();
    }

    public MenuItem actualizar(Long id, MenuItem data) {
        MenuItem item = menuItemRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Plato no encontrado"));

        item.setNombre(data.getNombre());
        item.setPrecio(data.getPrecio());
        item.setDisponible(data.isDisponible());

        return menuItemRepository.save(item);
    }

    public void eliminar(Long id) {
        if (pedidoDetalleRepository.existsByMenuItemId(id)) {
            throw new BusinessException("No se puede eliminar este plato porque ya tiene pedidos registrados. Márcalo como 'No disponible' en su lugar.");
        }
        menuItemRepository.deleteById(id);
    }
}
