CREATE TABLE IF NOT EXISTS contadores_numeracion (
    tipo VARCHAR(2) NOT NULL,
    anio INTEGER NOT NULL,
    ultimo_numero BIGINT NOT NULL,
    PRIMARY KEY (tipo, anio)
);
