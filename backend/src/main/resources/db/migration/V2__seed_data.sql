-- V2__seed_data.sql
-- Semilla de familias olfativas (ver SPEC.md) y fila de configuración (id=1).

INSERT INTO familia_olfativa (nombre) VALUES
    ('Cítrica'),
    ('Floral'),
    ('Amaderada'),
    ('Oriental/Ambarada'),
    ('Fougère'),
    ('Chipre'),
    ('Aromática'),
    ('Frutal'),
    ('Gourmand');

INSERT INTO configuracion (id) VALUES (1);
