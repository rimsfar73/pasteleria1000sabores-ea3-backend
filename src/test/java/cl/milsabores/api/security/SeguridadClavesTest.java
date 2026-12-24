
package cl.milsabores.api.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;

import static org.junit.jupiter.api.Assertions.*;

class SeguridadClavesTest {

    @TempDir
    Path directorio;

    private final Seguridad seguridad = new Seguridad();

    @Test
    void generaParRsaCuandoNoExistenClaves() throws Exception {

        KeyPair claves = seguridad.claves(
                directorio.toString());

        assertNotNull(claves.getPrivate());
        assertNotNull(claves.getPublic());

        assertEquals("RSA", claves.getPrivate().getAlgorithm());
        assertEquals("RSA", claves.getPublic().getAlgorithm());

        assertTrue(Files.isRegularFile(
                directorio.resolve("private.der")));

        assertTrue(Files.isRegularFile(
                directorio.resolve("public.der")));

        RSAPublicKey publica =
                (RSAPublicKey) claves.getPublic();

        assertEquals(2048, publica.getModulus().bitLength());
    }

    @Test
    void reutilizaClavesExistentesSinRegenerarlas() throws Exception {

        KeyPair primera = seguridad.claves(
                directorio.toString());

        KeyPair segunda = seguridad.claves(
                directorio.toString());

        assertArrayEquals(
                primera.getPrivate().getEncoded(),
                segunda.getPrivate().getEncoded());

        assertArrayEquals(
                primera.getPublic().getEncoded(),
                segunda.getPublic().getEncoded());
    }

    @Test
    void rechazaParSinClavePublica() throws Exception {

        seguridad.claves(directorio.toString());

        Files.delete(directorio.resolve("public.der"));

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> seguridad.claves(directorio.toString()));

        assertEquals(
                "Par de claves JWT incompleto.",
                error.getMessage());
    }

    @Test
    void rechazaParSinClavePrivada() throws Exception {

        seguridad.claves(directorio.toString());

        Files.delete(directorio.resolve("private.der"));

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> seguridad.claves(directorio.toString()));

        assertEquals(
                "Par de claves JWT incompleto.",
                error.getMessage());
    }

    @Test
    void permiteFirmarConPrivadaYVerificarConPublica()
            throws Exception {

        KeyPair claves = seguridad.claves(
                directorio.toString());

        byte[] mensaje = "Prueba de seguridad ETF"
                .getBytes(StandardCharsets.UTF_8);

        Signature firma =
                Signature.getInstance("SHA256withRSA");

        firma.initSign(claves.getPrivate());
        firma.update(mensaje);

        byte[] resultado = firma.sign();

        Signature verificador =
                Signature.getInstance("SHA256withRSA");

        verificador.initVerify(claves.getPublic());
        verificador.update(mensaje);

        assertTrue(verificador.verify(resultado));
    }

    @Test
    void rechazaFirmaCuandoElContenidoFueAlterado()
            throws Exception {

        KeyPair claves = seguridad.claves(
                directorio.toString());

        Signature firma =
                Signature.getInstance("SHA256withRSA");

        firma.initSign(claves.getPrivate());

        firma.update("Contenido original"
                .getBytes(StandardCharsets.UTF_8));

        byte[] resultado = firma.sign();

        Signature verificador =
                Signature.getInstance("SHA256withRSA");

        verificador.initVerify(claves.getPublic());

        verificador.update("Contenido modificado"
                .getBytes(StandardCharsets.UTF_8));

        assertFalse(verificador.verify(resultado));
    }

    @Test
    void rechazaClavesRsaIncompatibles() throws Exception {
        var generador = java.security.KeyPairGenerator.getInstance("RSA");
        generador.initialize(2048);

        var primera = generador.generateKeyPair();
        var segunda = generador.generateKeyPair();

        Files.write(directorio.resolve("private.der"),
                primera.getPrivate().getEncoded());

        Files.write(directorio.resolve("public.der"),
                segunda.getPublic().getEncoded());

        assertThrows(IllegalStateException.class,
                () -> seguridad.claves(directorio.toString()));
    }

    @Test
    void rechazaClaveRsaInsuficiente() throws Exception {
        var generador = java.security.KeyPairGenerator.getInstance("RSA");
        generador.initialize(1024);

        var par = generador.generateKeyPair();

        Files.write(directorio.resolve("private.der"),
                par.getPrivate().getEncoded());

        Files.write(directorio.resolve("public.der"),
                par.getPublic().getEncoded());

        assertThrows(IllegalStateException.class,
                () -> seguridad.claves(directorio.toString()));
    }

}
