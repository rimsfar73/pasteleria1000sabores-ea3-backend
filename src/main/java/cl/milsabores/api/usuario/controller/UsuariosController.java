package cl.milsabores.api.usuario.controller;

import cl.milsabores.api.dtos.Dtos;
import cl.milsabores.api.usuario.repository.UsuarioRepository;
import cl.milsabores.api.usuario.service.UsuariosService;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class UsuariosController {
  final UsuariosService service;
  final UsuarioRepository repo;

  public UsuariosController(UsuariosService s, UsuarioRepository r) {
    service = s;
    repo = r;
  }

  @Operation(summary="Listar usuarios [ADMIN]", description="Devuelve las cuentas activas sin exponer contraseñas ni hashes.")
  @GetMapping("/usuarios")
  @PreAuthorize("hasRole('admin')")
  public List<Dtos.UsuarioVista> lista() {
    return repo.findByActivoTrueOrderByNombre().stream().map(Dtos.UsuarioVista::de).toList();
  }

  @Operation(summary="Consultar usuario [ADMIN]", description="Obtiene los datos de una cuenta activa mediante su identificador.")
  @GetMapping("/usuarios/{id}")
  @PreAuthorize("hasRole('admin')")
  public Dtos.UsuarioVista detalle(@PathVariable String id) {
    return Dtos.UsuarioVista.de(service.buscar(id));
  }

  @Operation(summary="Crear usuario [ADMIN]", description="Registra una cuenta con validaciones de RUN, correo, contraseña y rol.")
  @PostMapping("/usuarios")
  @PreAuthorize("hasRole('admin')")
  @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
  public Dtos.UsuarioVista crear(@Valid @RequestBody Dtos.UsuarioEntrada d) {
    return Dtos.UsuarioVista.de(service.guardar(null, d, true));
  }

  @Operation(summary="Actualizar usuario [ADMIN]", description="Modifica los datos permitidos de una cuenta. El RUN permanece inmutable.")
  @PutMapping("/usuarios/{id}")
  @PreAuthorize("hasRole('admin')")
  public Dtos.UsuarioVista editar(
      @PathVariable String id, @Valid @RequestBody Dtos.UsuarioEntrada d) {
    return Dtos.UsuarioVista.de(service.guardar(id, d, true));
  }

  @Operation(summary="Desactivar usuario [ADMIN]", description="Realiza una baja lógica respetando las restricciones administrativas.")
  @DeleteMapping("/usuarios/{id}")
  @PreAuthorize("hasRole('admin')")
  @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
  public void eliminar(@PathVariable String id, Authentication a) {
    service.eliminar(id, a.getName());
  }

  public record VerificacionDuoc(boolean estudiante, String correoInstitucional) {}

  @Operation(summary="Validar condición DUOC [ADMIN]", description="No disponible para auto-registro; el administrador debe verificar la condición.", security={@SecurityRequirement(name="bearerAuth")})
  @PutMapping("/usuarios/{id}/beneficio-duoc")
  @PreAuthorize("hasRole('admin')")
  public Dtos.UsuarioVista verificarDuoc(@PathVariable String id,
      @RequestBody VerificacionDuoc datos) {
    return Dtos.UsuarioVista.de(service.certificarDuoc(id, datos.estudiante(), datos.correoInstitucional()));
  }

  @Operation(summary="Actualizar perfil [CLIENTE]", description="Permite al cliente modificar los datos autorizados de su propia cuenta.")
  @PutMapping("/perfil")
  @PreAuthorize("hasRole('cliente')")
  public Dtos.UsuarioVista perfil(Authentication a, @Valid @RequestBody Dtos.UsuarioEntrada d) {
    return Dtos.UsuarioVista.de(service.guardar(a.getName(), d, false));
  }
}
