-- V3__unique_perfume_natural_key.sql
-- Índice único sobre la clave natural (nombre + marca + presentacion_ml), case-insensitive.
-- Si ya hay duplicados, el bloque DO lanzará una excepción antes de crear el índice.

DO $$
DECLARE
    dup_count INTEGER;
BEGIN
    -- Verificar si ya existen duplicados sobre la clave natural (case-insensitive)
    SELECT COUNT(*) INTO dup_count
    FROM (
        SELECT lower(nombre), lower(marca), presentacion_ml
        FROM perfume
        GROUP BY lower(nombre), lower(marca), presentacion_ml
        HAVING COUNT(*) > 1
    ) sub;

    IF dup_count > 0 THEN
        RAISE EXCEPTION 'No se puede aplicar la constraint de clave natural única.
Hay % registros duplicados sobre (lower(nombre), lower(marca), presentacion_ml).
Para resolverlos, elimine o modifique las filas repetidas para que la combinación
de nombre, marca y presentación sea única en todas las filas.',
            dup_count;
    END IF;

    -- Crear el índice único funcional (case-insensitive en nombre y marca)
    CREATE UNIQUE INDEX idx_perfume_natural_key_lower
        ON perfume (lower(nombre), lower(marca), presentacion_ml);
END
$$;