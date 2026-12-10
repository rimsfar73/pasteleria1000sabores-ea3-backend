
package cl.milsabores.api.dtos;

import cl.milsabores.api.catalogo.entity.Producto;
import cl.milsabores.api.usuario.entity.Usuario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

// Los DTO definen qué acepta y devuelve la API.
// Nunca se devuelve claveHash.
public final class Dtos {

  public record Login(
      @NotBlank(message = "El correo es obligatorio.")
      @Email(message = "Ingresa un correo electrónico válido.")
      String correo,

      @NotBlank(message = "La contraseña es obligatoria.")
      String clave) {}

  public record UsuarioEntrada(
      @NotBlank(message = "El RUN es obligatorio.")
      @Size(max = 9, message = "El RUN no puede superar los 9 caracteres.")
      String run,

      @NotBlank(message = "El nombre es obligatorio.")
      @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.")
      String nombre,

      @NotBlank(message = "Los apellidos son obligatorios.")
      @Size(max = 100, message = "Los apellidos no pueden superar los 100 caracteres.")
      String apellidos,

      @NotBlank(message = "El correo es obligatorio.")
      @Email(message = "Ingresa un correo electrónico válido.")
      @Size(max = 100, message = "El correo no puede superar los 100 caracteres.")
      String correo,

      String clave,
      String confirmacion,

      @NotBlank(message = "La dirección es obligatoria.")
      @Size(max = 255, message = "La dirección no puede superar los 255 caracteres.")
      String direccion,

      @NotBlank(message = "La región es obligatoria.")
      String region,

      @NotBlank(message = "La comuna es obligatoria.")
      String comuna,

      String rol) {}

  public record UsuarioVista(
      String id,
      String run,
      String nombre,
      String apellidos,
      String correo,
      String direccion,
      String region,
      String comuna,
      String rol,
      boolean estudianteDuoc) {

    public static UsuarioVista de(Usuario u) {
      return new UsuarioVista(
          u.id,
          u.run,
          u.nombre,
          u.apellidos,
          u.correo,
          u.direccion,
          u.region,
          u.comuna,
          u.rol,
          u.estudianteDuoc);
    }
  }

  public record ProductoEntrada(
      @NotBlank(message = "El código del producto es obligatorio.")
      @Pattern(
          regexp = "[A-Z0-9_-]{1,30}",
          message = "El código debe contener entre 1 y 30 caracteres: letras mayúsculas, números, guiones o guiones bajos.")
      String codigo,

      @NotBlank(message = "El nombre del producto es obligatorio.")
      @Size(max = 150, message = "El nombre no puede superar los 150 caracteres.")
      String nombre,

      @NotBlank(message = "La descripción es obligatoria.")
      @Size(max = 2000, message = "La descripción no puede superar los 2000 caracteres.")
      String descripcion,

      @NotBlank(message = "La categoría es obligatoria.")
      String categoria,

      @NotNull(message = "El precio es obligatorio.")
      @DecimalMin(value = "1", message = "El precio debe ser igual o superior a $1.")
      @Digits(integer = 10, fraction = 0,
          message = "El precio debe ser un número entero de hasta 10 dígitos.")
      BigDecimal precio,

      @NotNull(message = "El stock es obligatorio.")
      @Min(value = 0, message = "El stock no puede ser negativo.")
      @Max(value = 1000000, message = "El stock no puede superar las 1.000.000 de unidades.")
      Integer stock,

      @Size(max = 255, message = "La ruta de la imagen no puede superar los 255 caracteres.")
      String imagen,

      boolean disponible,
      boolean personalizable,
      boolean sinAzucar,
      boolean sinGluten,
      boolean vegano) {}

  public record ProductoVista(
      String codigo,
      String nombre,
      String descripcion,
      String categoria,
      BigDecimal precio,
      int stock,
      String imagen,
      boolean disponible,
      boolean personalizable,
      boolean sinAzucar,
      boolean sinGluten,
      boolean vegano) {

    public static ProductoVista de(Producto p) {
      return new ProductoVista(
          p.codigo,
          p.nombre,
          p.descripcion,
          p.categoria.nombre,
          p.precio,
          p.stock,
          p.imagen,
          p.disponible,
          p.personalizable,
          p.sinAzucar,
          p.sinGluten,
          p.vegano);
    }
  }

  public record CategoriaEntrada(
      @NotBlank(message = "El nombre de la categoría es obligatorio.")
      @Size(max = 100, message = "La categoría no puede superar los 100 caracteres.")
      String nombre) {}

  public record Linea(
      @NotBlank(message = "El código del producto es obligatorio.")
      String codigo,

      @Min(value = 1, message = "La cantidad mínima es de una unidad.")
      @Max(value = 1000000, message = "La cantidad no puede superar las 1.000.000 de unidades.")
      int cantidad) {}

  public record PedidoEntrada(
      @NotEmpty(message = "El pedido debe contener al menos un producto.")
      @Size(max = 100, message = "El pedido no puede contener más de 100 líneas de productos.")
      List<@Valid Linea> items,

      @Size(max = 30, message = "El cupón no puede superar los 30 caracteres.")
      String cupon,

      @NotBlank(message = "La dirección de entrega es obligatoria.")
      @Size(max = 255, message = "La dirección no puede superar los 255 caracteres.")
      String direccion,

      @NotBlank(message = "La región es obligatoria.")
      String region,

      @NotBlank(message = "La comuna es obligatoria.")
      String comuna,

      @Size(max = 100, message = "El nombre del receptor no puede superar los 100 caracteres.")
      String nombreReceptor,

      @Email(message = "El correo del receptor no es válido.")
      @Size(max = 150, message = "El correo del receptor no puede superar los 150 caracteres.")
      String correoReceptor,

      @Pattern(
          regexp = "[+0-9 ]{8,20}",
          message = "El teléfono debe contener entre 8 y 20 caracteres: números, espacios o el signo +.")
      String telefono,

      @Size(max = 20, message = "El número de dirección no puede superar los 20 caracteres.")
      String numero,

      @Size(max = 500, message = "Las observaciones no pueden superar los 500 caracteres.")
      String observaciones,

      BigDecimal totalEsperado,

      @Pattern(
          regexp = "APROBADO|RECHAZADO",
          message = "El resultado del pago debe ser APROBADO o RECHAZADO.")
      String resultadoPago) {

    public PedidoEntrada(
        List<Linea> items,
        String cupon,
        String direccion,
        String region,
        String comuna) {

      this(items, cupon, direccion, region, comuna,
          null, null, null, null, null, null, null);
    }

    public PedidoEntrada(
        List<Linea> items,
        String cupon,
        String direccion,
        String region,
        String comuna,
        String nombreReceptor,
        String correoReceptor,
        String telefono,
        String numero,
        String observaciones,
        BigDecimal totalEsperado) {

      this(items, cupon, direccion, region, comuna,
          nombreReceptor, correoReceptor, telefono, numero,
          observaciones, totalEsperado, null);
    }
  }

  public record DetalleVista(
      String codigo,
      String nombre,
      int cantidad,
      BigDecimal precio,
      BigDecimal subtotal) {}

  public record PedidoVista(
      String id,
      String usuarioId,
      java.time.Instant fecha,
      String estado,
      String direccion,
      String region,
      String comuna,
      String cupon,
      BigDecimal subtotal,
      BigDecimal descuento,
      BigDecimal total,
      List<DetalleVista> items,
      BigDecimal totalNeto,
      BigDecimal totalIva,
      BigDecimal tasaIva,
      String nombreReceptor,
      String correoReceptor,
      String telefono,
      String numero,
      String observaciones) {}

  public record ConsultaEntrada(
      @NotBlank(message = "El nombre es obligatorio.")
      @Size(max = 100, message = "El nombre no puede superar los 100 caracteres.")
      String nombre,

      @Email(message = "Ingresa un correo electrónico válido.")
      @NotBlank(message = "El correo es obligatorio.")
      @Size(max = 100, message = "El correo no puede superar los 100 caracteres.")
      String correo,

      @NotBlank(message = "El comentario es obligatorio.")
      @Size(max = 500, message = "El comentario no puede superar los 500 caracteres.")
      String comentario) {}
}
