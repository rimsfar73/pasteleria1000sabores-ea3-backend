const fs = require("fs");
const path = require("path");

const base = "http://127.0.0.1:18080/api/v1";

const coleccion = {
  info: {
    name: "Pasteleria 1000 Sabores - ETF",
    description: "Pruebas funcionales sobre pasteleria_etf_demo. Ejecutar en orden.",
    schema: "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
  },
  item: []
};

function agregar(nombre, metodo, ruta, estado, opciones = {}) {
  const headers = [];

  if (opciones.token) {
    headers.push({
      key: "Authorization",
      value: "Bearer {{accessToken}}"
    });
  }

  if (metodo !== "GET") {
    headers.push({
      key: "X-XSRF-TOKEN",
      value: "{{csrfToken}}"
    });
  }

  const request = {
    method: metodo,
    header: headers,
    auth: { type: "noauth" },
    url: base + ruta
  };

  if (opciones.body !== undefined) {
    headers.push({
      key: "Content-Type",
      value: "application/json"
    });

    request.body = {
      mode: "raw",
      raw: typeof opciones.body === "string"
        ? opciones.body
        : JSON.stringify(opciones.body, null, 2),
      options: { raw: { language: "json" } }
    };
  }

  const event = [];

  if (opciones.pre) {
    event.push({
      listen: "prerequest",
      script: {
        type: "text/javascript",
        exec: opciones.pre.split("\n")
      }
    });
  }

  event.push({
    listen: "test",
    script: {
      type: "text/javascript",
      exec: [
        `pm.test("HTTP ${estado}", () => pm.response.to.have.status(${estado}));`,
        `if (pm.response.code !== ${estado}) {`,
        `  pm.execution.setNextRequest(null);`,
        `} else {`,
        ...(opciones.test || "").split("\n"),
        `}`
      ]
    }
  });

  coleccion.item.push({ name: nombre, request, event });
}

agregar("01 - Health", "GET", "/health", 200, {
  test: `pm.test("API operativa", () => {
    pm.expect(pm.response.json().estado).to.eql("ok");
  });`
});

agregar("02 - Usuarios sin JWT", "GET", "/usuarios", 401);

agregar("03 - Categorias publicas", "GET", "/categorias", 200, {
  test: `const categorias = pm.response.json();
  pm.test("Catalogo inicializado", () => {
    pm.expect(categorias.length).to.be.above(0);
  });
  pm.variables.set("categoria", categorias[0]);
  const sufijo = Date.now().toString();
  pm.variables.set("codigo", "ETF_" + sufijo);
  pm.variables.set("correoPrueba", "etf" + sufijo + "@gmail.com");

  const numero = String(90000000 + Math.floor(Math.random() * 9999999));
  let suma = 0, factor = 2;
  for (let i = numero.length - 1; i >= 0; i--) {
    suma += Number(numero[i]) * factor;
    factor = factor === 7 ? 2 : factor + 1;
  }
  const resto = 11 - suma % 11;
  pm.variables.set("runPrueba", numero + (
    resto === 11 ? "0" : resto === 10 ? "K" : String(resto)
  ));`
});

function csrf(nombre) {
  agregar(nombre, "GET", "/auth/csrf", 200, {
    test: `const token = pm.response.json().token;
    pm.test("Token CSRF recibido", () => {
      pm.expect(token).to.be.a("string").and.not.empty;
    });
    pm.variables.set("csrfToken", token);`
  });
}

function login(nombre, correo, rol) {
  agregar(nombre, "POST", "/auth/login", 200, {
    body: "{{loginBody}}",
    pre: `const clave = pm.environment.get("demoPassword");
    if (!clave) throw new Error("Configura demoPassword");
    pm.variables.set("loginBody", JSON.stringify({
      correo: "${correo}", clave
    }));`,
    test: `const datos = pm.response.json();
    pm.test("JWT recibido", () => {
      pm.expect(datos.accessToken.split(".")).to.have.lengthOf(3);
    });
    pm.test("Rol correcto", () => {
      pm.expect(datos.usuario.rol).to.eql("${rol}");
    });
    pm.test("Refresh cookie protegida", () => {
      const cookie = pm.response.headers.get("Set-Cookie") || "";
      pm.expect(cookie).to.include("HttpOnly");
      pm.expect(cookie).to.include("SameSite=Strict");
    });
    pm.variables.set("accessToken", datos.accessToken);`
  });
}

csrf("04 - CSRF administrador");
login("05 - Login administrador", "admin@pasteleria.cl", "admin");

agregar("06 - Sesion administrador", "GET", "/auth/me", 200, {
  token: true,
  test: `pm.test("Administrador autenticado", () => {
    pm.expect(pm.response.json().rol).to.eql("admin");
  });`
});

function producto(precio) {
  return `pm.variables.set("productoBody", JSON.stringify({
    codigo: pm.variables.get("codigo"),
    nombre: "Producto ETF",
    descripcion: "Producto temporal de pruebas",
    categoria: pm.variables.get("categoria"),
    precio: ${precio},
    stock: 20,
    imagen: null,
    disponible: true,
    personalizable: false,
    sinAzucar: false,
    sinGluten: false,
    vegano: false
  }));`;
}

agregar("07 - Crear producto", "POST", "/productos", 201, {
  token: true,
  body: "{{productoBody}}",
  pre: producto(15000),
  test: `pm.test("Producto creado", () => {
    pm.expect(pm.response.json().codigo)
      .to.eql(pm.variables.get("codigo"));
  });`
});

agregar("08 - Leer producto", "GET", "/productos/{{codigo}}", 200, {
  test: `pm.test("Precio persistido", () => {
    pm.expect(Number(pm.response.json().precio)).to.eql(15000);
  });`
});

agregar("09 - Actualizar producto", "PUT", "/productos/{{codigo}}", 200, {
  token: true,
  body: "{{productoBody}}",
  pre: producto(18000)
});

agregar("10 - Verificar actualizacion", "GET", "/productos/{{codigo}}", 200, {
  test: `pm.test("Nuevo precio persistido", () => {
    pm.expect(Number(pm.response.json().precio)).to.eql(18000);
  });`
});

agregar("11 - Eliminar producto", "DELETE", "/productos/{{codigo}}", 204, {
  token: true
});

agregar("12 - Producto eliminado", "GET", "/productos/{{codigo}}", 404);

function usuario(nombre, nuevo) {
  return `pm.variables.set("usuarioBody", JSON.stringify({
    run: pm.variables.get("runPrueba"),
    nombre: "${nombre}",
    apellidos: "Prueba ETF",
    correo: pm.variables.get("correoPrueba"),
    clave: ${nuevo ? '"T" + String(Date.now()).slice(-8)' : 'null'},
    confirmacion: null,
    direccion: "Direccion de prueba 123",
    region: "Metropolitana de Santiago",
    comuna: "Melipilla",
    rol: "cliente"
  }));
  const datos = JSON.parse(pm.variables.get("usuarioBody"));
  datos.confirmacion = datos.clave;
  pm.variables.set("usuarioBody", JSON.stringify(datos));`;
}

agregar("13 - Crear usuario", "POST", "/usuarios", 201, {
  token: true,
  body: "{{usuarioBody}}",
  pre: usuario("Usuario ETF", true),
  test: `const datos = pm.response.json();
  pm.variables.set("usuarioId", datos.id);
  pm.test("Usuario creado sin exponer hash", () => {
    pm.expect(datos.id).to.be.a("string").and.not.empty;
    pm.expect(datos).not.to.have.property("claveHash");
  });`
});

agregar("14 - Leer usuario", "GET", "/usuarios/{{usuarioId}}", 200, {
  token: true,
  test: `pm.test("Usuario persistido", () => {
    pm.expect(pm.response.json().correo)
      .to.eql(pm.variables.get("correoPrueba"));
  });`
});

agregar("15 - Actualizar usuario", "PUT", "/usuarios/{{usuarioId}}", 200, {
  token: true,
  body: "{{usuarioBody}}",
  pre: usuario("Usuario ETF Editado", false)
});

agregar("16 - Verificar usuario actualizado", "GET", "/usuarios/{{usuarioId}}", 200, {
  token: true,
  test: `pm.test("Nombre actualizado", () => {
    pm.expect(pm.response.json().nombre)
      .to.eql("Usuario ETF Editado");
  });`
});

agregar("17 - Desactivar usuario", "DELETE", "/usuarios/{{usuarioId}}", 204, {
  token: true
});

agregar("18 - Usuario desactivado", "GET", "/usuarios/{{usuarioId}}", 404, {
  token: true
});

agregar("19 - Logout administrador", "POST", "/auth/logout", 204);

agregar("20 - JWT revocado", "GET", "/auth/me", 401, {
  token: true
});

csrf("21 - CSRF cliente");
login("22 - Login cliente", "cliente@gmail.com", "cliente");

agregar("23 - Cliente sin permisos administrativos", "GET", "/usuarios", 403, {
  token: true
});

agregar("24 - Cliente no puede crear productos", "POST", "/productos", 403, {
  token: true,
  body: "{{productoBody}}",
  pre: producto(15000)
});

agregar("25 - Logout cliente", "POST", "/auth/logout", 204);

const destino = path.join(
  __dirname,
  "Pasteleria-ETF.postman_collection.json"
);


// Sincronizacion CSRF antes del logout
for (const [origen, destino, nombre] of [
  ["04 - CSRF administrador", "19 - Logout administrador", "18b - CSRF antes de logout administrador"],
  ["04 - CSRF administrador", "25 - Logout cliente", "24b - CSRF antes de logout cliente"]
]) {
  const original = coleccion.item.find(i => i.name === origen);
  const indice = coleccion.item.findIndex(i => i.name === destino);

  if (!original || indice < 0) {
    throw new Error("Solicitud no encontrada: " + destino);
  }

  const copia = JSON.parse(JSON.stringify(original));
  copia.name = nombre;
  coleccion.item.splice(indice, 0, copia);
}

fs.writeFileSync(destino, JSON.stringify(coleccion, null, 2) + "\n");

console.log("Coleccion generada:", destino);
console.log("Solicitudes:", coleccion.item.length);
