-- ============================================================================
-- TEQMED SpA - TeqGastos
-- Esquema SQL MySQL / MariaDB (compatible con XAMPP / phpMyAdmin)
-- Base de datos: teqgastos_db
-- Sin mockdata de rendiciones, gastos ni auditoría (solo catálogos maestros).
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `teqgastos_db`
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `teqgastos_db`;

-- 1. Usuarios corporativos y registrados
CREATE TABLE IF NOT EXISTS `usuarios` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `rut` VARCHAR(20) NOT NULL UNIQUE,
  `nombre` VARCHAR(150) NOT NULL,
  `clave` VARCHAR(255) NOT NULL,
  `rol` ENUM('TECNICO', 'SUPERVISOR', 'FINANZAS') NOT NULL DEFAULT 'TECNICO',
  `email` VARCHAR(150) NOT NULL,
  `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX `idx_usuarios_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Catálogo de Centros de Costo (Hospitales / Clínicas)
CREATE TABLE IF NOT EXISTS `centros_costo` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `codigo` VARCHAR(32) NOT NULL UNIQUE,
  `nombre` VARCHAR(200) NOT NULL,
  `ciudad` VARCHAR(100) NOT NULL,
  `presupuesto_clp` DOUBLE NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Catálogo de Categorías de Gasto
CREATE TABLE IF NOT EXISTS `categorias_gasto` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `codigo` VARCHAR(32) NOT NULL UNIQUE,
  `nombre` VARCHAR(120) NOT NULL,
  `tope_maximo_clp` DOUBLE NOT NULL DEFAULT 0,
  `requiere_comprobante` TINYINT(1) NOT NULL DEFAULT 1,
  `icono` VARCHAR(64) NOT NULL DEFAULT 'receipt'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Rendiciones de Gastos (registros reales creados desde la app o SQL)
CREATE TABLE IF NOT EXISTS `rendiciones` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `titulo` VARCHAR(255) NOT NULL,
  `fecha_inicio` VARCHAR(32) NOT NULL,
  `fecha_fin` VARCHAR(32) NOT NULL,
  `tecnico_nombre` VARCHAR(150) NOT NULL,
  `tecnico_rut` VARCHAR(20) NOT NULL,
  `centro_costo_id` INT NOT NULL,
  `centro_costo_nombre` VARCHAR(200) NOT NULL,
  `fondo_inicial` DOUBLE NOT NULL DEFAULT 0,
  `estado` ENUM(
    'BORRADOR',
    'ENVIADA',
    'OBSERVADA',
    'APROBADA_JEFATURA',
    'APROBADA_FINANZAS',
    'REEMBOLSADA',
    'RECHAZADA'
  ) NOT NULL DEFAULT 'BORRADOR',
  `firma_supervisor_base64` LONGTEXT NULL,
  `observacion_jefatura` TEXT NULL,
  `idempotency_key` VARCHAR(128) NOT NULL UNIQUE,
  `created_at` BIGINT NOT NULL,
  `last_modified` BIGINT NOT NULL,
  INDEX `idx_rendiciones_tecnico_rut` (`tecnico_rut`),
  INDEX `idx_rendiciones_estado` (`estado`),
  INDEX `idx_rendiciones_centro_costo` (`centro_costo_id`),
  CONSTRAINT `fk_rendiciones_centro_costo`
    FOREIGN KEY (`centro_costo_id`) REFERENCES `centros_costo`(`id`)
    ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Gastos asociados a Rendiciones
CREATE TABLE IF NOT EXISTS `gastos` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `rendicion_id` INT NOT NULL,
  `categoria_id` INT NOT NULL,
  `categoria_nombre` VARCHAR(120) NOT NULL,
  `fecha_gasto` VARCHAR(32) NOT NULL,
  `rut_proveedor` VARCHAR(32) NOT NULL,
  `nombre_proveedor` VARCHAR(200) NOT NULL,
  `nro_comprobante` VARCHAR(80) NOT NULL,
  `monto_clp` DOUBLE NOT NULL,
  `tipo_moneda` ENUM('CLP', 'UF', 'USD') NOT NULL DEFAULT 'CLP',
  `monto_original` DOUBLE NOT NULL,
  `tasa_conversion` DOUBLE NOT NULL DEFAULT 1.0,
  `forma_pago` ENUM('REEMBOLSO_PROPIO', 'FONDO_POR_RENDIR', 'TARJETA_CORPORATIVA') NOT NULL DEFAULT 'REEMBOLSO_PROPIO',
  `estado` ENUM('REGISTRADO', 'APROBADO', 'OBSERVADO', 'RECHAZADO') NOT NULL DEFAULT 'REGISTRADO',
  `foto_comprobante_uri` TEXT NULL,
  `foto_comprobante_url` TEXT NULL,
  `justificacion_tope` TEXT NULL,
  `observacion_supervisor` TEXT NULL,
  `origen_teq_ruta` TINYINT(1) NOT NULL DEFAULT 0,
  `ubicacion_gps` VARCHAR(100) NULL,
  `es_factura_afecta` TINYINT(1) NOT NULL DEFAULT 0,
  `monto_neto_clp` DOUBLE NOT NULL DEFAULT 0,
  `monto_iva_clp` DOUBLE NOT NULL DEFAULT 0,
  `idempotency_key` VARCHAR(128) NOT NULL UNIQUE,
  `created_at` BIGINT NOT NULL,
  `last_modified` BIGINT NOT NULL,
  INDEX `idx_gastos_rendicion` (`rendicion_id`),
  INDEX `idx_gastos_categoria` (`categoria_id`),
  INDEX `idx_gastos_proveedor_folio` (`rut_proveedor`, `nro_comprobante`),
  CONSTRAINT `fk_gastos_rendicion`
    FOREIGN KEY (`rendicion_id`) REFERENCES `rendiciones`(`id`)
    ON DELETE CASCADE
    ON UPDATE CASCADE,
  CONSTRAINT `fk_gastos_categoria`
    FOREIGN KEY (`categoria_id`) REFERENCES `categorias_gasto`(`id`)
    ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Bitácora de Auditoría por Rendición
CREATE TABLE IF NOT EXISTS `auditoria` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `rendicion_id` INT NOT NULL,
  `usuario_nombre` VARCHAR(150) NOT NULL,
  `usuario_rut` VARCHAR(20) NOT NULL,
  `accion` VARCHAR(80) NOT NULL,
  `detalle` TEXT NOT NULL,
  `fecha_hora` VARCHAR(64) NOT NULL,
  `timestamp` BIGINT NOT NULL,
  INDEX `idx_auditoria_rendicion` (`rendicion_id`),
  CONSTRAINT `fk_auditoria_rendicion`
    FOREIGN KEY (`rendicion_id`) REFERENCES `rendiciones`(`id`)
    ON DELETE CASCADE
    ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Catálogo de Tramos TeqRuta
CREATE TABLE IF NOT EXISTS `tramos_teqruta` (
  `id` VARCHAR(32) PRIMARY KEY,
  `tramo` VARCHAR(200) NOT NULL,
  `kilometros` DOUBLE NOT NULL,
  `peajes_clp` DOUBLE NOT NULL,
  `combustible_clp` DOUBLE NOT NULL,
  `fecha` VARCHAR(32) NOT NULL,
  `origen_nombre` VARCHAR(150) NOT NULL,
  `origen_lat` DOUBLE NOT NULL,
  `origen_lng` DOUBLE NOT NULL,
  `destino_nombre` VARCHAR(150) NOT NULL,
  `destino_lat` DOUBLE NOT NULL,
  `destino_lng` DOUBLE NOT NULL,
  `puntos_ruta` LONGTEXT NOT NULL,
  `peajes_detalle` LONGTEXT NOT NULL,
  `tiempo_estimado` VARCHAR(40) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Telemetría de Conductores de Flota
CREATE TABLE IF NOT EXISTS `conductores_flota` (
  `id` VARCHAR(32) PRIMARY KEY,
  `nombre` VARCHAR(150) NOT NULL,
  `rut` VARCHAR(20) NOT NULL,
  `vehiculo` VARCHAR(120) NOT NULL,
  `patente` VARCHAR(20) NOT NULL,
  `tramo_id` VARCHAR(32) NOT NULL,
  `estado` ENUM('EN_RUTA', 'EN_PEAJE', 'EN_HOSPITAL', 'DETENIDO') NOT NULL DEFAULT 'EN_RUTA',
  `lat` DOUBLE NOT NULL,
  `lng` DOUBLE NOT NULL,
  `velocidad_kmh` DOUBLE NOT NULL DEFAULT 0,
  `progreso` DOUBLE NOT NULL DEFAULT 0,
  `especialidad` VARCHAR(150) NOT NULL,
  `ultima_actualizacion` BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. Refresh Tokens JWT activos
CREATE TABLE IF NOT EXISTS `refresh_tokens` (
  `id` INT AUTO_INCREMENT PRIMARY KEY,
  `token` VARCHAR(512) NOT NULL UNIQUE,
  `rut` VARCHAR(20) NOT NULL,
  `expires_at` BIGINT NOT NULL,
  INDEX `idx_refresh_tokens_rut` (`rut`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- Catálogos Maestros (necesarios para crear rendiciones y gastos)
-- ============================================================================

INSERT IGNORE INTO `centros_costo` (`id`, `codigo`, `nombre`, `ciudad`, `presupuesto_clp`) VALUES
  (1, 'CC-HRC-01', 'Hospital Regional Guillermo Grant Benavente', 'Concepción', 3500000),
  (2, 'CC-HLH-02', 'Hospital Las Higueras', 'Talcahuano', 2800000),
  (3, 'CC-CAS-03', 'Clínica Andes Salud Concepción', 'Concepción', 2400000),
  (4, 'CC-HCS-04', 'Hospital Clínico del Sur', 'Concepción', 2200000),
  (5, 'CC-HLA-05', 'Hospital Víctor Ríos Ruiz', 'Los Ángeles', 2900000),
  (6, 'CC-HRT-06', 'Hospital Dr. Hernán Henríquez Aravena', 'Temuco', 3100000);

INSERT IGNORE INTO `categorias_gasto` (`id`, `codigo`, `nombre`, `tope_maximo_clp`, `requiere_comprobante`, `icono`) VALUES
  (1, 'COMB', 'Combustible', 60000, 1, 'local_gas_station'),
  (2, 'PEAJE', 'Peajes', 25000, 1, 'toll'),
  (3, 'ESTAC', 'Estacionamiento', 15000, 1, 'local_parking'),
  (4, 'ALIM', 'Alimentación', 22000, 1, 'restaurant'),
  (5, 'HOTEL', 'Alojamiento', 75000, 1, 'hotel'),
  (6, 'INSUMOS', 'Insumos Urgentes', 150000, 1, 'medical_services');

INSERT IGNORE INTO `conductores_flota` (`id`, `nombre`, `rut`, `vehiculo`, `patente`, `tramo_id`, `estado`, `lat`, `lng`, `velocidad_kmh`, `progreso`, `especialidad`, `ultima_actualizacion`) VALUES
  ('DRV-01', 'Gerardo Galán', '17.482.913-K', 'Toyota Hilux 4x4', 'KZ-RT-42', 'TR-01', 'EN_RUTA', -36.8850, -72.8250, 92, 0.28, 'Pabellón Quirúrgico y Anestesia', 1732550000000),
  ('DRV-02', 'Carlos Mendoza', '15.420.913-7', 'Peugeot Partner Cargo', 'LP-XJ-18', 'TR-02', 'EN_RUTA', -37.9550, -72.4340, 88, 0.52, 'Imagenología y Ecógrafos', 1732550000000),
  ('DRV-03', 'Matías Rojas', '18.312.509-2', 'Nissan NP300 Navara', 'RT-GH-91', 'TR-04', 'EN_PEAJE', -36.7450, -72.7630, 76, 0.42, 'Monitores Multiparámetro UCI', 1732550000000);
