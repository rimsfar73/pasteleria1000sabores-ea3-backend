-- Indices para claves foraneas

CREATE INDEX idx_producto_categoria
    ON producto (categoria);

CREATE INDEX idx_detalle_pedido_pedido
    ON detalle_pedido (pedido_id);

CREATE INDEX idx_detalle_pedido_producto
    ON detalle_pedido (producto_codigo);
