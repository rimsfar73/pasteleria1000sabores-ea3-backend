package cl.milsabores.api.auth.service;

import cl.milsabores.api.common.exception.ApiException;
import cl.milsabores.api.dtos.Dtos;
import cl.milsabores.api.usuario.entity.SesionRefresh;
import cl.milsabores.api.usuario.repository.SesionRefreshRepository;
import cl.milsabores.api.usuario.entity.Usuario;
import cl.milsabores.api.usuario.repository.UsuarioRepository;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {

  private static final String HASH_FICTICIO =
      new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
          .encode(UUID.randomUUID().toString());

  final UsuarioRepository usuarios;
  final SesionRefreshRepository sesiones;
  final PasswordEncoder passwords;
  final JwtEncoder encoder;
  final LimitadorLogin limitador;

  @Value("${app.issuer}")
  String issuer;

  @Value("${app.audience}")
  String audience;

  @Value("${app.access-minutes}")
  long minutes;

  @Value("${app.refresh-days}")
  long days;

  public AuthService(
      UsuarioRepository u, SesionRefreshRepository s, PasswordEncoder p, JwtEncoder e, LimitadorLogin limitador) {
    usuarios = u;
    sesiones = s;
    passwords = p;
    encoder = e;
    this.limitador = limitador;
  }

  public record Resultado(String accessToken, Dtos.UsuarioVista usuario, String refresh) {}

  public Resultado login(Dtos.Login d) {
    String correo = d.correo().trim().toLowerCase(Locale.ROOT);
    limitador.registrarIntento(correo);

    Usuario u =
        usuarios.findByCorreo(correo).filter(x -> x.activo).orElse(null);
    boolean claveValida = passwords.matches(
        d.clave(), u == null ? HASH_FICTICIO : u.claveHash);

    if (u == null || !claveValida)
      throw new ApiException(401, "Correo o contraseña incorrectos.");
    Resultado resultado = nueva(u);
    limitador.exito(correo);
    return resultado;
  }

  public Resultado renovar(String refresh) {
    if (refresh == null) throw new ApiException(401, "Sesión vencida.");
    SesionRefresh s =
        sesiones
            .bloquear(hash(refresh))
            .filter(x -> !x.revocada && x.vence.isAfter(Instant.now()) && x.usuario.activo)
            .orElseThrow(() -> new ApiException(401, "Sesión vencida."));
    s.revocada = true;
    return nueva(s.usuario);
  }

  public void salir(String refresh) {
    if (refresh != null) sesiones.bloquear(hash(refresh)).ifPresent(s -> s.revocada = true);
  }

  private Resultado nueva(Usuario u) {
    byte[] bytes = new byte[48];
    new SecureRandom().nextBytes(bytes);
    String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    SesionRefresh s = new SesionRefresh();
    s.hash = hash(refresh);
    s.usuario = u;
    s.vence = Instant.now().plus(Duration.ofDays(days));
    sesiones.save(s);
    Instant now = Instant.now();
    var claims =
        JwtClaimsSet.builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .subject(u.id)
            .issuedAt(now)
            .expiresAt(now.plusSeconds(minutes * 60))
            .claim("rol", u.rol)
            .claim("ver", u.tokenVersion)
            .claim("sid", s.hash)
            .build();
    return new Resultado(
        encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue(),
        Dtos.UsuarioVista.de(u),
        refresh);
  }

  public static String hash(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
