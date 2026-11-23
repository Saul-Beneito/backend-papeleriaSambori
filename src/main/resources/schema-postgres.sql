-- ============================================================
-- Script de Creación para PostgreSQL - Papelería Sambori
-- ============================================================

-- 1. Crear la base de datos (ejecutar desde psql o pgAdmin con usuario admin/postgres):
-- CREATE DATABASE papeleriasamboridb;

-- Conectarse a la base de datos antes de crear las tablas:
-- \c papeleriasamboridb;

-- 2. Tabla Usuarios
CREATE TABLE IF NOT EXISTS usuarios (
    id_usuario BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    rol VARCHAR(50) NOT NULL DEFAULT 'CLIENTE',
    bloqueado BOOLEAN NOT NULL DEFAULT FALSE,
    email_verificado BOOLEAN NOT NULL DEFAULT TRUE,
    codigo_verificacion VARCHAR(6),
    codigo_verificacion_expira TIMESTAMP WITH TIME ZONE
);

-- 3. Tabla Productos
CREATE TABLE IF NOT EXISTS productos (
    id_producto BIGSERIAL PRIMARY KEY,
    nombre VARCHAR(200) NOT NULL,
    descripcion TEXT,
    precio NUMERIC(10, 2) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    categoria VARCHAR(100) NOT NULL,
    autor VARCHAR(150),
    isbn VARCHAR(50)
);

-- 4. Tabla Pedidos
CREATE TABLE IF NOT EXISTS pedidos (
    id_pedido BIGSERIAL PRIMARY KEY,
    id_cliente BIGINT NOT NULL,
    tipo_pedido VARCHAR(50) NOT NULL, -- 'COMPRA', 'FOTOCOPIAS', 'LIBRO'
    detalles_pedido TEXT,
    monto_total NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    estado VARCHAR(50) NOT NULL DEFAULT 'PENDIENTE', -- 'PENDIENTE', 'EN_PROCESO', 'LISTO', 'ENTREGADO', 'CANCELADO'
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pedido_cliente FOREIGN KEY (id_cliente) REFERENCES usuarios(id_usuario) ON DELETE CASCADE
);
