-- V4__catalog_query_indexes.sql
-- Índices para apoyar filtros y ordenes del catálogo público y admin.
-- Ninguno duplica los de V1 (idx_perfume_familia_olfativa, idx_perfume_genero,
-- idx_perfume_stock, idx_perfume_created_at, idx_imagen_unica_principal)
-- ni V3 (idx_perfume_natural_key_lower).

-- 1. Índice sobre lower(marca) para el filtro por marca en queries públicos.
--   Usado por searchPublic(): lower(p.marca) = :marcaLower y por findPublicWithOrder:
--   lower(p.marca) like :searchPattern. Un B-tree sobre la expresión case-insensitive
--   permite que PostgreSQL use el índice directamente sin función full-table scan.
CREATE INDEX idx_perfume_marca_lower
    ON perfume (lower(marca));

-- 2. Índice compuesto para el orden de destacados/home.
--    Soporta el ORDER BY del findPublicWithOrder: destacado DESC, nuevo DESC,
--    createdAt DESC, id DESC. También ayuda al servicio al aplicar el orden
--    personalizado después del CASE stock>0. Al estar sobre booleanos y marca
--    de alta cardinalidad, evita sort degenerado sobre todo el catálogo.
CREATE INDEX idx_perfume_home_sort
    ON perfume (destacado DESC, nuevo DESC, created_at DESC, id DESC);

-- 3. Índice parcial en destacado WHERE stock > 0 para la home.
--    Está sobre (destacado DESC) SOLO las filas con stock > 0.
--    Justificación:
--    - El repositorio findByDestacadoTrueAndStockGreaterThan(0) usa exactamente
--      este filtro; el índice parcial es más chico y más rápido que uno completo.
--    - La home muestra máximo 8 destacados disponibles; el índice parcial
--      evita escanear productos agotados que nunca aparecerán en la home.
--    - No duplica idx_perfume_stock de V1: este cubre stock en general, este
--      cubre el caso stock>0 + destacado juntos, reduciendo la cardinalidad efectiva.
CREATE INDEX idx_perfume_destacado_disponible
    ON perfume (destacado DESC)
    WHERE stock > 0;

-- 4. Evaluación de índice sobre precio.
--    No se agrega índice sobre `precio` porque ningún query actual filtra ni
--    ordena por la columna `precio` directamente. El filtro "oferta" usa
--    `precioOferta is not null` (distinta a `precio`), y no hay evidencia de
--    que futuras consultas requerirán orden o rango sobre `precio`. Evitamos
--    así un índice de baja cardinalidad/alto mantenimiento sin beneficio
--    comprobado, alineándose con "evitar índices redundantes" del spec.
--    Si en el futuro surge necesidad, se añadirá en una migración posterior.