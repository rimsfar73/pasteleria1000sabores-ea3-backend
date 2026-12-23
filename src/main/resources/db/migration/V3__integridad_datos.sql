-- Integridad de usuarios
ALTER TABLE usuario
    ALTER COLUMN rol SET NOT NULL,
    ALTER COLUMN clave_hash SET NOT NULL,
    ADD CONSTRAINT usuario_hash_no_vacio
        CHECK (TRIM(clave_hash) <> '');

-- Integridad de sesiones
ALTER TABLE sesion_refresh
    ALTER COLUMN vence SET NOT NULL;

-- Integridad de productos
ALTER TABLE producto
    ALTER COLUMN precio SET NOT NULL;

-- Integridad de detalles
ALTER TABLE detalle_pedido
    ALTER COLUMN precio SET NOT NULL,
    ADD CONSTRAINT detalle_precio_positivo
        CHECK (precio > 0);

-- Integridad comercial
ALTER TABLE pedido
    ALTER COLUMN fecha SET NOT NULL,
    ALTER COLUMN idempotencia SET NOT NULL,
    ALTER COLUMN huella SET NOT NULL,
    ALTER COLUMN subtotal SET NOT NULL,
    ALTER COLUMN descuento SET NOT NULL,
    ALTER COLUMN total SET NOT NULL,
    ALTER COLUMN total_neto SET NOT NULL,
    ALTER COLUMN total_iva SET NOT NULL,
    ALTER COLUMN tasa_iva SET NOT NULL,

    ADD CONSTRAINT pedido_importes_validos
        CHECK (
            subtotal >= 0
            AND descuento >= 0
            AND total >= 0
            AND subtotal - descuento = total
        ),

    ADD CONSTRAINT pedido_desglose_iva_valido
        CHECK (
            total_neto >= 0
            AND total_iva >= 0
            AND total_neto + total_iva = total
        ),

    ADD CONSTRAINT pedido_tasa_iva_valida
        CHECK (tasa_iva BETWEEN 0 AND 1),

    ADD CONSTRAINT pedido_huella_no_vacia
        CHECK (TRIM(huella) <> '');
