-- V1__initial_schema.sql
-- Esquema inicial del MVP Isabel Perfumes (Fase 2: modelo de datos).

CREATE TABLE familia_olfativa (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR UNIQUE NOT NULL
);

CREATE TABLE perfume (
    id BIGSERIAL PRIMARY KEY,
    nombre VARCHAR NOT NULL,
    marca VARCHAR NOT NULL,
    replica BOOLEAN NOT NULL DEFAULT false,
    descripcion TEXT,
    familia_olfativa_id BIGINT NOT NULL,
    genero VARCHAR NOT NULL,
    presentacion_ml INT NOT NULL,
    concentracion VARCHAR,
    precio NUMERIC(12,2) NOT NULL,
    precio_oferta NUMERIC(12,2),
    stock INT NOT NULL DEFAULT 0,
    destacado BOOLEAN NOT NULL DEFAULT false,
    nuevo BOOLEAN NOT NULL DEFAULT false,
    piramide_olfativa TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    updated_at TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT fk_perfume_familia_olfativa
        FOREIGN KEY (familia_olfativa_id) REFERENCES familia_olfativa (id),
    CONSTRAINT chk_perfume_presentacion_ml CHECK (presentacion_ml > 0),
    CONSTRAINT chk_perfume_stock CHECK (stock >= 0),
    CONSTRAINT chk_perfume_precio CHECK (precio >= 0),
    CONSTRAINT chk_perfume_precio_oferta CHECK (precio_oferta IS NULL OR precio_oferta < precio)
);

CREATE TABLE imagen (
    id BIGSERIAL PRIMARY KEY,
    perfume_id BIGINT NOT NULL,
    url TEXT NOT NULL,
    public_id TEXT,
    orden INT NOT NULL DEFAULT 0,
    principal BOOLEAN NOT NULL DEFAULT false,
    CONSTRAINT fk_imagen_perfume
        FOREIGN KEY (perfume_id) REFERENCES perfume (id) ON DELETE CASCADE
);

CREATE TABLE admin_user (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR UNIQUE NOT NULL,
    password_hash VARCHAR NOT NULL
);

CREATE TABLE configuracion (
    id BIGINT PRIMARY KEY,
    whatsapp VARCHAR,
    instagram VARCHAR,
    direccion VARCHAR,
    horarios VARCHAR,
    texto_retiro TEXT,
    hero_titulo VARCHAR,
    hero_subtitulo VARCHAR,
    sobre_texto TEXT,
    CONSTRAINT chk_configuracion_id CHECK (id = 1)
);

CREATE INDEX idx_perfume_familia_olfativa ON perfume (familia_olfativa_id);
CREATE INDEX idx_perfume_genero ON perfume (genero);
CREATE INDEX idx_perfume_stock ON perfume (stock);
CREATE INDEX idx_perfume_created_at ON perfume (created_at);
CREATE UNIQUE INDEX idx_imagen_unica_principal ON imagen (perfume_id) WHERE principal;
