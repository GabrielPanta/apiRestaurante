package com.gpanta.apiRestaurant.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.gpanta.apiRestaurant.exception.BusinessException;
import com.gpanta.apiRestaurant.model.Rol;
import com.gpanta.apiRestaurant.model.Usuario;
import com.gpanta.apiRestaurant.repository.PedidoRepository;
import com.gpanta.apiRestaurant.repository.UsuarioRepository;

@Service
public class UsuarioService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PedidoRepository pedidoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public List<Usuario> getAllUsuarios() {
        return usuarioRepository.findAll();
    }

    public Usuario actualizarUsuario(Long id, Usuario datos, String emailActual) {
        Usuario existente = usuarioRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Usuario no encontrado"));

        if (datos.getNombre() == null || datos.getNombre().isBlank()) {
            throw new BusinessException("El nombre es obligatorio");
        }

        if (datos.getEmail() == null || datos.getEmail().isBlank()) {
            throw new BusinessException("El correo electrónico es obligatorio");
        }

        String nuevoEmail = datos.getEmail().trim().toLowerCase();
        if (!nuevoEmail.equalsIgnoreCase(existente.getEmail())) {
            usuarioRepository.findByEmail(nuevoEmail).ifPresent(otro -> {
                if (!otro.getId().equals(id)) {
                    throw new BusinessException("Ya existe otro usuario con ese correo electrónico");
                }
            });
        }

        boolean esUsuarioActual = existente.getEmail().equalsIgnoreCase(emailActual);
        if (esUsuarioActual && datos.getRol() != null && datos.getRol() != Rol.ADMIN) {
            throw new BusinessException("No puedes cambiar tu propio rol de administrador");
        }

        existente.setNombre(datos.getNombre().trim());
        existente.setEmail(nuevoEmail);
        if (datos.getRol() != null) {
            existente.setRol(datos.getRol());
        }
        if (datos.getPassword() != null && !datos.getPassword().isBlank()) {
            existente.setPassword(passwordEncoder.encode(datos.getPassword()));
        }

        return usuarioRepository.save(existente);
    }

    public Usuario cambiarEstado(Long id, boolean activo, String emailActual) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Usuario no encontrado"));

        if (!activo && usuario.getEmail().equalsIgnoreCase(emailActual)) {
            throw new BusinessException("No puedes inhabilitar tu propia cuenta");
        }

        usuario.setActivo(activo);
        return usuarioRepository.save(usuario);
    }

    public void eliminarUsuario(Long id, String emailActual) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Usuario no encontrado"));

        if (usuario.getEmail().equalsIgnoreCase(emailActual)) {
            throw new BusinessException("No puedes eliminar tu propia cuenta");
        }

        if (pedidoRepository.existsByMozoId(id)) {
            throw new BusinessException("No se puede eliminar este usuario porque tiene pedidos registrados. Inhabilítalo en su lugar.");
        }

        usuarioRepository.deleteById(id);
    }
}
