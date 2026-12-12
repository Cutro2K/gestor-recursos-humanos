-- =============================================================================
-- SEED DE DATOS DE PRUEBA, AISLADO POR CASO DE USO
-- =============================================================================
-- Cada caso de uso tiene sus propios datos. Nada se comparte entre casos de uso:
-- si una prueba cambia el estado de un dato (da de baja un factor, completa un
-- cuestionario, etc.), las pruebas de los demás casos de uso no se ven afectadas.
--
-- Convención para encontrar los datos de cada CU:
--   * Códigos:  C<nn>-PUE-xx, C<nn>-COMP-xx, C<nn>-FAC-xx   (p. ej. C16-FAC-01)
--   * Nombres:  empiezan con "CU<nn> "                      (p. ej. "CU16 Empatía")
--   * Opciones de respuesta: "CU<nn>_..."                   (p. ej. CU24_FRECUENCIA)
--   * Candidatos: nro_candidato con el número de CU como prefijo
--     (101-107 → CU 01, 601-604 → CU 06, 2301 → CU 23, 2501-2511 → CU 25, 2601-2609 → CU 26,
--      2801-2810 → CU 28)
--   * Claves de cuestionario: "CU<nn>..." (8 caracteres)
-- Como las búsquedas son por "contiene", buscar "CU16" muestra solo los datos del CU 16.
--
-- La guía de qué dato usar en cada prueba está en casos-uso-test/<CU>/casos-de-prueba.md.
-- Para volver al estado inicial basta con ejecutar este script de nuevo.
--
-- Consultores (comunes a todos los CU; ningún CU cambia su estado). Las
-- contraseñas están en LDAP (ldap/10-consultores.ldif):
--   ADMIN      / admin123  → activo
--   CONSULTOR2 / pass456   → inactivo en la base (el login debe rechazarlo)
-- =============================================================================

-- La API corre con la zona America/Argentina/Buenos_Aires (ApiApplication) y las
-- columnas son TIMESTAMP sin zona: las fechas se calculan en esa misma zona.
SET TIME ZONE 'America/Argentina/Buenos_Aires';

TRUNCATE TABLE
    sesion,
    registro_ejecucion_proceso,
    registro_auditoria,
    resultado_factor,
    resultado_competencia,
    respuesta_candidato,
    opcion_cuestionario,
    pregunta_cuestionario,
    bloque_cuestionario,
    cuestionario,
    modelo_opcion,
    modelo_pregunta,
    modelo_factor,
    modelo_competencia,
    modelo_evaluacion,
    evaluacion,
    pregunta_item_opcion,
    pregunta,
    item_opcion,
    opcion_respuesta,
    factor,
    puesto_competencia,
    competencia,
    puesto,
    candidato,
    consultor
RESTART IDENTITY CASCADE;

-- =============================================================================
-- FUNCIONES AUXILIARES (temporales: desaparecen al terminar la sesión de psql)
-- =============================================================================

-- Opción de respuesta con sus ítems; el orden de visualización es la posición en el arreglo.
CREATE FUNCTION pg_temp.seed_opcion(p_nombre TEXT, p_descripcion TEXT, p_items TEXT[])
RETURNS BIGINT LANGUAGE plpgsql AS $$
DECLARE
    v_id BIGINT;
BEGIN
    INSERT INTO opcion_respuesta (nombre, descripcion) VALUES (p_nombre, p_descripcion)
    RETURNING id INTO v_id;
    INSERT INTO item_opcion (opcion_respuesta_id, orden, descripcion)
    SELECT v_id, t.orden, t.descripcion
    FROM unnest(p_items) WITH ORDINALITY AS t(descripcion, orden);
    RETURN v_id;
END $$;

-- Pregunta con una ponderación por ítem (en el orden de los ítems de la opción).
CREATE FUNCTION pg_temp.seed_pregunta(
    p_factor TEXT, p_opcion TEXT, p_nombre TEXT, p_enunciado TEXT, p_ponderaciones NUMERIC[],
    p_descripcion TEXT DEFAULT NULL, p_activa BOOLEAN DEFAULT TRUE, p_eliminada BOOLEAN DEFAULT FALSE)
RETURNS BIGINT LANGUAGE plpgsql AS $$
DECLARE
    v_id BIGINT;
    v_factor BIGINT;
    v_opcion BIGINT;
BEGIN
    SELECT id INTO STRICT v_factor FROM factor WHERE codigo = p_factor;
    SELECT id INTO STRICT v_opcion FROM opcion_respuesta WHERE nombre = p_opcion AND NOT eliminada;
    IF cardinality(p_ponderaciones) <> (SELECT count(*) FROM item_opcion WHERE opcion_respuesta_id = v_opcion) THEN
        RAISE EXCEPTION 'La pregunta % debe tener una ponderación por ítem de %', p_nombre, p_opcion;
    END IF;
    INSERT INTO pregunta (factor_id, opcion_respuesta_id, nombre, enunciado, descripcion, activa, eliminada)
    VALUES (v_factor, v_opcion, p_nombre, p_enunciado, p_descripcion, p_activa, p_eliminada)
    RETURNING id INTO v_id;
    INSERT INTO pregunta_item_opcion (pregunta_id, item_opcion_id, ponderacion)
    SELECT v_id, io.id, p_ponderaciones[io.orden]
    FROM item_opcion io WHERE io.opcion_respuesta_id = v_opcion;
    RETURN v_id;
END $$;

-- Evaluación con su modelo congelado, igual que lo arma el CU 25: por cada competencia
-- del puesto, los factores activos con al menos 2 preguntas activas, sus preguntas y
-- las opciones con la ponderación de cada pregunta. La versión identifica la evaluación.
CREATE FUNCTION pg_temp.seed_evaluacion(p_puesto TEXT, p_version TEXT, p_fecha TIMESTAMP)
RETURNS BIGINT LANGUAGE plpgsql AS $$
DECLARE
    v_puesto puesto%ROWTYPE;
    v_evaluacion BIGINT;
    v_modelo BIGINT;
    v_mc BIGINT;
    v_mf BIGINT;
    v_mp BIGINT;
    r_comp RECORD;
    r_fac RECORD;
    r_preg RECORD;
BEGIN
    SELECT * INTO STRICT v_puesto FROM puesto WHERE codigo = p_puesto;
    INSERT INTO evaluacion (consultor_id, puesto_id, fecha_creacion, version_modelo, nombre_archivo_excel)
    VALUES (
        (SELECT id FROM consultor WHERE username = 'ADMIN'), v_puesto.id, p_fecha, p_version,
        to_char(p_fecha, 'YYYY-MM-DD-HH24-MI') || '-'
            || regexp_replace(translate(v_puesto.nombre, 'áéíóúÁÉÍÓÚñÑüÜ', 'aeiouAEIOUnNuU'), '[^A-Za-z0-9]', '', 'g')
            || '.xls')
    RETURNING id INTO v_evaluacion;

    INSERT INTO modelo_evaluacion (evaluacion_id, fecha_congelamiento, version)
    VALUES (v_evaluacion, p_fecha, p_version) RETURNING id INTO v_modelo;

    FOR r_comp IN
        SELECT c.id, c.codigo, c.nombre, c.tipo, pc.ponderacion_minima
        FROM puesto_competencia pc JOIN competencia c ON c.id = pc.competencia_id
        WHERE pc.puesto_id = v_puesto.id ORDER BY c.codigo
    LOOP
        INSERT INTO modelo_competencia (modelo_evaluacion_id, competencia_origen_id, codigo_snapshot,
                                        nombre_snapshot, tipo_snapshot, ponderacion_minima_snapshot)
        VALUES (v_modelo, r_comp.id, r_comp.codigo, r_comp.nombre, r_comp.tipo, r_comp.ponderacion_minima)
        RETURNING id INTO v_mc;

        FOR r_fac IN
            SELECT f.id, f.codigo, f.nombre, f.orden FROM factor f
            WHERE f.competencia_id = r_comp.id AND NOT f.eliminado
              AND (SELECT count(*) FROM pregunta p WHERE p.factor_id = f.id AND p.activa AND NOT p.eliminada) >= 2
            ORDER BY f.orden
        LOOP
            INSERT INTO modelo_factor (modelo_competencia_id, factor_origen_id, codigo_snapshot, nombre_snapshot, orden_snapshot)
            VALUES (v_mc, r_fac.id, r_fac.codigo, r_fac.nombre, r_fac.orden) RETURNING id INTO v_mf;

            FOR r_preg IN
                SELECT p.id, p.nombre, p.enunciado, p.descripcion FROM pregunta p
                WHERE p.factor_id = r_fac.id AND p.activa AND NOT p.eliminada ORDER BY p.id
            LOOP
                INSERT INTO modelo_pregunta (modelo_factor_id, pregunta_origen_id, nombre_snapshot,
                                             enunciado_snapshot, descripcion_snapshot)
                VALUES (v_mf, r_preg.id, r_preg.nombre, r_preg.enunciado, r_preg.descripcion)
                RETURNING id INTO v_mp;

                INSERT INTO modelo_opcion (modelo_pregunta_id, item_opcion_origen_id, orden_snapshot,
                                           descripcion_snapshot, ponderacion_snapshot)
                SELECT v_mp, io.id, io.orden, io.descripcion, pio.ponderacion
                FROM pregunta_item_opcion pio JOIN item_opcion io ON io.id = pio.item_opcion_id
                WHERE pio.pregunta_id = r_preg.id ORDER BY io.orden;
            END LOOP;
        END LOOP;
    END LOOP;
    RETURN v_evaluacion;
END $$;

-- Cuestionario de un candidato en la evaluación identificada por su versión.
-- Los plazos por defecto son muy largos (1 año) para que no venzan durante las pruebas;
-- los cuestionarios que deben vencer los acortan explícitamente.
CREATE FUNCTION pg_temp.seed_cuestionario(
    p_version TEXT, p_nro_candidato BIGINT, p_clave TEXT, p_estado TEXT, p_generacion TIMESTAMP,
    p_inicio TIMESTAMP DEFAULT NULL, p_fin TIMESTAMP DEFAULT NULL, p_accesos INTEGER DEFAULT 0,
    p_max_accesos INTEGER DEFAULT 99, p_min_activo INTEGER DEFAULT 525600,
    p_min_resolucion INTEGER DEFAULT 525600, p_puntaje NUMERIC DEFAULT NULL)
RETURNS BIGINT LANGUAGE plpgsql AS $$
DECLARE
    v_id BIGINT;
BEGIN
    INSERT INTO cuestionario (
        evaluacion_id, candidato_id, clave_ingreso, estado, fecha_generacion, fecha_inicio, fecha_fin,
        ultimo_ingreso, fecha_cambio_estado, cantidad_accesos, cantidad_maxima_accesos,
        minutos_maximos_activo, minutos_maximos_resolucion, preguntas_por_bloque, puntaje_total)
    VALUES (
        (SELECT id FROM evaluacion WHERE version_modelo = p_version),
        (SELECT id FROM candidato WHERE nro_candidato = p_nro_candidato),
        p_clave, p_estado, p_generacion, p_inicio, p_fin,
        CASE WHEN p_accesos > 0 THEN COALESCE(p_fin, p_inicio, p_generacion) END,
        COALESCE(p_fin, p_inicio, p_generacion),
        p_accesos, p_max_accesos, p_min_activo, p_min_resolucion, 2, p_puntaje)
    RETURNING id INTO v_id;
    RETURN v_id;
END $$;

-- Bloques de un cuestionario EN_PROCESO, como los arma "Aceptar instrucciones" del CU 26:
-- todas las preguntas del modelo mezcladas (orden fijo, derivado de la clave) en bloques
-- de "preguntas_por_bloque". Los primeros p_respondidos bloques quedan respondidos con la
-- opción de mayor orden de cada pregunta.
CREATE FUNCTION pg_temp.seed_bloques(p_cuestionario BIGINT, p_respondidos INTEGER)
RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE
    v_por_bloque INTEGER;
    v_fecha TIMESTAMP;
    v_bloque BIGINT;
    v_numero INTEGER := 0;
    v_indice INTEGER := 0;
    v_respondido BOOLEAN := FALSE;
    v_pc BIGINT;
    r RECORD;
BEGIN
    SELECT preguntas_por_bloque, COALESCE(fecha_inicio, fecha_generacion) INTO v_por_bloque, v_fecha
    FROM cuestionario WHERE id = p_cuestionario;

    FOR r IN
        SELECT mp.id, mp.enunciado_snapshot
        FROM cuestionario c
        JOIN modelo_evaluacion me ON me.evaluacion_id = c.evaluacion_id
        JOIN modelo_competencia mc ON mc.modelo_evaluacion_id = me.id
        JOIN modelo_factor mf ON mf.modelo_competencia_id = mc.id
        JOIN modelo_pregunta mp ON mp.modelo_factor_id = mf.id
        WHERE c.id = p_cuestionario
        ORDER BY md5(mp.id::TEXT || c.clave_ingreso)
    LOOP
        IF v_indice % v_por_bloque = 0 THEN
            v_numero := v_numero + 1;
            v_respondido := v_numero <= p_respondidos;
            INSERT INTO bloque_cuestionario (cuestionario_id, numero, completado, fecha_completado)
            VALUES (p_cuestionario, v_numero, v_respondido, CASE WHEN v_respondido THEN v_fecha END)
            RETURNING id INTO v_bloque;
        END IF;
        v_indice := v_indice + 1;

        INSERT INTO pregunta_cuestionario (bloque_cuestionario_id, modelo_pregunta_id, orden, enunciado_snapshot, respondida)
        VALUES (v_bloque, r.id, (v_indice - 1) % v_por_bloque + 1, r.enunciado_snapshot, v_respondido)
        RETURNING id INTO v_pc;

        INSERT INTO opcion_cuestionario (pregunta_cuestionario_id, modelo_opcion_id, orden, descripcion_snapshot, ponderacion_snapshot)
        SELECT v_pc, mo.id, mo.orden_snapshot, mo.descripcion_snapshot, mo.ponderacion_snapshot
        FROM modelo_opcion mo WHERE mo.modelo_pregunta_id = r.id;

        IF v_respondido THEN
            INSERT INTO respuesta_candidato (pregunta_cuestionario_id, opcion_cuestionario_id, fecha_respuesta)
            SELECT v_pc, oc.id, v_fecha FROM opcion_cuestionario oc
            WHERE oc.pregunta_cuestionario_id = v_pc ORDER BY oc.orden DESC LIMIT 1;
        END IF;
    END LOOP;
END $$;

-- Resultado de una competencia de un cuestionario COMPLETO (y el mismo puntaje en cada
-- uno de sus factores: en estos modelos cada competencia evaluada tiene un solo factor).
CREATE FUNCTION pg_temp.seed_resultado(p_clave TEXT, p_competencia TEXT, p_puntaje NUMERIC)
RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE
    v_cuestionario BIGINT;
    v_mc BIGINT;
    v_rc BIGINT;
BEGIN
    SELECT c.id, mc.id INTO STRICT v_cuestionario, v_mc
    FROM cuestionario c
    JOIN modelo_evaluacion me ON me.evaluacion_id = c.evaluacion_id
    JOIN modelo_competencia mc ON mc.modelo_evaluacion_id = me.id
    WHERE c.clave_ingreso = p_clave AND mc.codigo_snapshot = p_competencia;

    INSERT INTO resultado_competencia (cuestionario_id, modelo_competencia_id, puntaje_obtenido)
    VALUES (v_cuestionario, v_mc, p_puntaje) RETURNING id INTO v_rc;
    INSERT INTO resultado_factor (resultado_competencia_id, modelo_factor_id, puntaje_obtenido)
    SELECT v_rc, mf.id, p_puntaje FROM modelo_factor mf WHERE mf.modelo_competencia_id = v_mc;
END $$;

-- =============================================================================
-- CONSULTORES (comunes)
-- =============================================================================
INSERT INTO consultor (username, nombre, apellido, email, activo, fecha_creacion)
VALUES
    ('ADMIN', 'Carlos', 'Gómez', 'carlos.gomez@capitalhumano.com', TRUE, LOCALTIMESTAMP),
    ('CONSULTOR2', 'Laura', 'Martínez', 'laura.martinez@capitalhumano.com', FALSE, LOCALTIMESTAMP);

-- =============================================================================
-- CANDIDATOS
-- =============================================================================
INSERT INTO candidato (nro_candidato, apellido, nombre, tipo_documento, nro_documento, fecha_nacimiento,
                       genero, nacionalidad, email, escolaridad, eliminado)
VALUES
    -- CU 01 · Autenticar usuario
    (101, 'Benítez',  'Lucas',    'DNI', '30100101', '1990-01-15', 'H', 'Argentina', 'lucas.benitez@cu01.test',   'Universitario', FALSE),
    (102, 'Acosta',   'Sofía',    'DNI', '30100102', '1991-02-20', 'M', 'Argentina', 'sofia.acosta@cu01.test',    'Terciario', FALSE),
    (103, 'Ríos',     'Martín',   'PP',  'AB100103', '1989-03-10', 'H', 'Uruguaya',  'martin.rios@cu01.test',     'Posgrado', FALSE),
    (104, 'Duarte',   'Carla',    'DNI', '30100104', '1992-04-05', 'M', 'Argentina', 'carla.duarte@cu01.test',    'Secundario', FALSE),
    (105, 'Escobar',  'Nicolás',  'DNI', '30100105', '1993-05-25', 'H', 'Argentina', 'nicolas.escobar@cu01.test', 'Universitario', TRUE),
    (106, 'Ferreyra', 'Julieta',  'LE',  '30100106', '1988-06-30', 'M', 'Argentina', 'julieta.ferreyra@cu01.test','Universitario', FALSE),
    (107, 'Godoy',    'Ramiro',   'DNI', '30100107', '1994-07-12', 'H', 'Argentina', 'ramiro.godoy@cu01.test',    'Terciario', FALSE),
    -- CU 06 · Importar candidatos
    (601, 'Castro',   'Mariano',  'DNI', '30600601', '1990-08-01', 'H', 'Argentina', 'mariano.castro@cu06.test',  'Universitario', FALSE),
    (602, 'Díaz',     'Paula',    'DNI', '30600602', '1991-09-02', 'M', 'Argentina', 'paula.diaz@cu06.test',      'Terciario', FALSE),
    (603, 'Romero',   'Ezequiel', 'DNI', '30600603', '1992-10-03', 'H', 'Argentina', 'ezequiel.romero@cu06.test', 'Secundario', FALSE),
    (604, 'Molina',   'Rocío',    'DNI', '30600604', '1993-11-04', 'M', 'Argentina', 'rocio.molina@cu06.test',    'Universitario', FALSE),
    -- CU 23 · Dar de baja pregunta (solo para abrir el asistente de evaluación, no se evalúa)
    (2301, 'Hidalgo', 'Marcos',   'DNI', '32300001', '1991-03-15', 'H', 'Argentina', 'marcos.hidalgo@cu23.test',  'Universitario', FALSE),
    -- CU 25 · Evaluar candidatos
    (2501, 'Gómez',   'Valentina','DNI', '32500001', '1995-01-10', 'M', 'Argentina', 'valentina.gomez@cu25.test', 'Universitario', FALSE),
    (2502, 'Herrera', 'Tomás',    'DNI', '32500002', '1994-02-11', 'H', 'Argentina', 'tomas.herrera@cu25.test',   'Universitario', FALSE),
    (2503, 'Ibarra',  'Lucía',    'DNI', '32500003', '1996-03-12', 'M', 'Argentina', 'lucia.ibarra@cu25.test',    'Terciario', FALSE),
    (2504, 'Juárez',  'Pedro',    'DNI', '32500004', '1993-04-13', 'H', 'Argentina', 'pedro.juarez@cu25.test',    'Universitario', FALSE),
    (2505, 'Kramer',  'Elena',    'DNI', '32500005', '1992-05-14', 'M', 'Alemana',   'elena.kramer@cu25.test',    'Posgrado', FALSE),
    (2506, 'Luna',    'Diego',    'PP',  'PP250006', '1991-06-15', 'H', 'Chilena',   'diego.luna@cu25.test',      'Universitario', FALSE),
    (2507, 'Méndez',  'Camila',   'DNI', '32500007', '1997-07-16', 'M', 'Argentina', 'camila.mendez@cu25.test',   'Universitario', FALSE),
    (2508, 'Navarro', 'Bruno',    'DNI', '32500008', '1990-08-17', 'H', 'Argentina', 'bruno.navarro@cu25.test',   'Terciario', FALSE),
    (2509, 'Ortiz',   'Abril',    'DNI', '32500009', '1998-09-18', 'M', 'Argentina', 'abril.ortiz@cu25.test',     'Secundario', FALSE),
    (2510, 'Paz',     'Joaquín',  'DNI', '32500010', '1989-10-19', 'H', 'Argentina', 'joaquin.paz@cu25.test',     'Universitario', FALSE),
    (2511, 'Zárate',  'Inés',     'DNI', '32500011', '1990-11-20', 'M', 'Argentina', 'ines.zarate@cu25.test',     'Universitario', TRUE),
    -- CU 26 · Completar cuestionario
    (2601, 'Pereyra',  'Agustina','DNI', '32600001', '1995-01-21', 'M', 'Argentina', 'agustina.pereyra@cu26.test','Universitario', FALSE),
    (2602, 'Quinteros','Benjamín','DNI', '32600002', '1994-02-22', 'H', 'Argentina', 'benjamin.quinteros@cu26.test','Universitario', FALSE),
    (2603, 'Ramírez',  'Celeste', 'DNI', '32600003', '1993-03-23', 'M', 'Argentina', 'celeste.ramirez@cu26.test', 'Terciario', FALSE),
    (2604, 'Suárez',   'Damián',  'DNI', '32600004', '1992-04-24', 'H', 'Argentina', 'damian.suarez@cu26.test',   'Universitario', FALSE),
    (2605, 'Toledo',   'Emilia',  'DNI', '32600005', '1991-05-25', 'M', 'Argentina', 'emilia.toledo@cu26.test',   'Posgrado', FALSE),
    (2606, 'Urquiza',  'Facundo', 'DNI', '32600006', '1990-06-26', 'H', 'Argentina', 'facundo.urquiza@cu26.test', 'Universitario', FALSE),
    (2607, 'Vallejos', 'Gabriela','DNI', '32600007', '1989-07-27', 'M', 'Argentina', 'gabriela.vallejos@cu26.test','Secundario', FALSE),
    (2608, 'Werner',   'Hernán',  'DNI', '32600008', '1988-08-28', 'H', 'Argentina', 'hernan.werner@cu26.test',   'Universitario', FALSE),
    (2609, 'Yáñez',    'Irene',   'DNI', '32600009', '1997-09-29', 'M', 'Argentina', 'irene.yanez@cu26.test',     'Terciario', FALSE),
    -- CU 28 · Emitir orden de mérito
    (2801, 'Quiroga', 'Andrés',   'DNI', '32800001', '1990-01-01', 'H', 'Argentina', 'andres.quiroga@cu28.test',  'Universitario', FALSE),
    (2802, 'Ramos',   'Beatriz',  'DNI', '32800002', '1991-02-02', 'M', 'Argentina', 'beatriz.ramos@cu28.test',   'Universitario', FALSE),
    (2803, 'Sosa',    'Carlos',   'DNI', '32800003', '1992-03-03', 'H', 'Argentina', 'carlos.sosa@cu28.test',     'Terciario', FALSE),
    (2804, 'Torres',  'Daniela',  'DNI', '32800004', '1993-04-04', 'M', 'Argentina', 'daniela.torres@cu28.test',  'Universitario', FALSE),
    (2805, 'Ulloa',   'Esteban',  'DNI', '32800005', '1994-05-05', 'H', 'Argentina', 'esteban.ulloa@cu28.test',   'Secundario', FALSE),
    (2806, 'Vega',    'Florencia','DNI', '32800006', '1995-06-06', 'M', 'Argentina', 'florencia.vega@cu28.test',  'Universitario', FALSE),
    (2807, 'Wagner',  'Gabriel',  'DNI', '32800007', '1996-07-07', 'H', 'Argentina', 'gabriel.wagner@cu28.test',  'Universitario', FALSE),
    (2808, 'Zapata',  'Hilda',    'DNI', '32800008', '1997-08-08', 'M', 'Argentina', 'hilda.zapata@cu28.test',    'Terciario', FALSE),
    (2809, 'Aguirre', 'Ignacio',  'DNI', '32800009', '1988-09-09', 'H', 'Argentina', 'ignacio.aguirre@cu28.test', 'Universitario', FALSE),
    (2810, 'Bravo',   'Josefina', 'DNI', '32800010', '1989-10-10', 'M', 'Argentina', 'josefina.bravo@cu28.test',  'Posgrado', FALSE);

-- =============================================================================
-- COMPETENCIAS
-- =============================================================================
INSERT INTO competencia (codigo, nombre, descripcion, tipo, eliminada)
VALUES
    -- CU 01 (soporte del cuestionario de login)
    ('C01-COMP-01', 'CU01 Competencia de autenticación', 'Soporte del cuestionario para probar el login de candidatos.', 'TECNICA', FALSE),
    -- CU 08 (competencia de los puestos a buscar)
    ('C08-COMP-01', 'CU08 Análisis financiero', 'Interpretación de estados contables y flujos de fondos.', 'TECNICA', FALSE),
    -- CU 09 (catálogo para armar las características del puesto)
    ('C09-COMP-01', 'CU09 Negociación', 'Capacidad para alcanzar acuerdos beneficiosos.', 'ACTITUDINAL', FALSE),
    ('C09-COMP-02', 'CU09 Oratoria', 'Expresión oral frente a grupos.', 'ACTITUDINAL', FALSE),
    ('C09-COMP-03', 'CU09 Excel avanzado', 'Tablas dinámicas, fórmulas y macros.', 'TECNICA', FALSE),
    -- CU 12 (búsqueda de competencias)
    ('C12-COMP-01', 'CU12 Comunicación oral', 'Claridad al transmitir ideas en forma verbal.', 'ACTITUDINAL', FALSE),
    ('C12-COMP-02', 'CU12 Comunicación escrita', 'Redacción clara y precisa de documentos.', 'ACTITUDINAL', FALSE),
    ('C12-COMP-03', 'CU12 Programación Java', 'Desarrollo de aplicaciones con Java y Spring.', 'TECNICA', FALSE),
    -- CU 13 (duplicados en el alta)
    ('C13-COMP-01', 'CU13 Competencia existente', 'Sirve para probar código y nombre duplicados.', 'TECNICA', FALSE),
    -- CU 16 (gestión de factores)
    ('C16-COMP-01', 'CU16 Atención al cliente', 'Trato con clientes internos y externos.', 'ACTITUDINAL', FALSE),
    ('C16-COMP-02', 'CU16 Ventas', 'Proceso comercial completo.', 'TECNICA', FALSE),
    -- CU 17 (alta de factor)
    ('C17-COMP-01', 'CU17 Liderazgo', 'Conducción de equipos de trabajo.', 'ACTITUDINAL', FALSE),
    ('C17-COMP-02', 'CU17 Competencia sin factores', 'No tiene factores: cualquier orden está libre.', 'TECNICA', FALSE),
    ('C17-COMP-03', 'CU17 Competencia eliminada', 'Dada de baja: no admite factores nuevos.', 'TECNICA', TRUE),
    -- CU 18 (modificar factor)
    ('C18-COMP-01', 'CU18 Organización', 'Orden y método en el trabajo.', 'ACTITUDINAL', FALSE),
    ('C18-COMP-02', 'CU18 Creatividad', 'Generación de ideas nuevas.', 'ACTITUDINAL', FALSE),
    -- CU 19 (baja de factor)
    ('C19-COMP-01', 'CU19 Seguridad informática', 'Buenas prácticas de seguridad de la información.', 'TECNICA', FALSE),
    -- CU 20 (gestión de preguntas)
    ('C20-COMP-01', 'CU20 Trabajo en equipo', 'Colaboración con otros para lograr objetivos comunes.', 'ACTITUDINAL', FALSE),
    ('C20-COMP-02', 'CU20 Adaptabilidad', 'Respuesta positiva ante los cambios.', 'ACTITUDINAL', FALSE),
    -- CU 21 (alta de pregunta)
    ('C21-COMP-01', 'CU21 Orientación a resultados', 'Foco en el cumplimiento de objetivos.', 'ACTITUDINAL', FALSE),
    ('C21-COMP-02', 'CU21 Integridad', 'Actuar con coherencia y honestidad.', 'ACTITUDINAL', FALSE),
    -- CU 22 (modificar pregunta)
    ('C22-COMP-01', 'CU22 Pensamiento analítico', 'Descomposición y análisis de problemas.', 'TECNICA', FALSE),
    -- CU 23 (baja de pregunta)
    ('C23-COMP-01', 'CU23 Responsabilidad', 'Cumplimiento de compromisos asumidos.', 'ACTITUDINAL', FALSE),
    -- CU 25 (evaluar candidatos)
    ('C25-COMP-01', 'CU25 Planificación de proyectos', 'Cronogramas, hitos y presupuestos.', 'TECNICA', FALSE),
    ('C25-COMP-02', 'CU25 Comunicación efectiva', 'Transmisión clara de información al equipo.', 'ACTITUDINAL', FALSE),
    ('C25-COMP-03', 'CU25 Arquitectura de sistemas', 'Sin factores: no puede evaluarse.', 'TECNICA', FALSE),
    ('C25-COMP-04', 'CU25 Ética profesional', 'Su único factor tiene 1 pregunta: no puede evaluarse.', 'ACTITUDINAL', FALSE),
    -- CU 26 (completar cuestionario)
    ('C26-COMP-01', 'CU26 Estadística', 'Probabilidad e inferencia estadística.', 'TECNICA', FALSE),
    ('C26-COMP-02', 'CU26 Visualización de datos', 'Comunicación de datos con gráficos.', 'TECNICA', FALSE),
    -- CU 28 (orden de mérito)
    ('C28-COMP-01', 'CU28 Gestión operativa', 'Administración de procesos operativos.', 'TECNICA', FALSE),
    ('C28-COMP-02', 'CU28 Liderazgo de equipos', 'Conducción de equipos operativos.', 'ACTITUDINAL', FALSE),
    -- CU 30 (soporte de la pregunta que usa la opción a modificar)
    ('C30-COMP-01', 'CU30 Calidad', 'Trabajo sin errores y según estándares.', 'TECNICA', FALSE),
    -- CU 31 (soporte de las preguntas que usan las opciones a eliminar)
    ('C31-COMP-01', 'CU31 Negociación', 'Capacidad para persuadir y acordar.', 'ACTITUDINAL', FALSE);

-- =============================================================================
-- PUESTOS Y SUS COMPETENCIAS REQUERIDAS
-- =============================================================================
INSERT INTO puesto (codigo, nombre, descripcion, empresa, eliminado)
VALUES
    ('C01-PUE-01', 'CU01 Puesto de autenticación', 'Soporte de los cuestionarios del login de candidatos.', 'Empresa CU01', FALSE),
    ('C08-PUE-01', 'CU08 Analista Contable', 'Registración contable y conciliaciones.', 'Contadores Asociados CU08', FALSE),
    ('C08-PUE-02', 'CU08 Auditor Interno', 'Control interno y auditoría de procesos.', 'Contadores Asociados CU08', FALSE),
    ('C08-PUE-03', 'CU08 Tesorero', 'Gestión de fondos y pagos.', 'Finanzas del Litoral CU08', FALSE),
    ('C09-PUE-01', 'CU09 Puesto existente', 'Sirve para probar código y nombre duplicados.', 'Empresa CU09', FALSE),
    ('C23-PUE-01', 'CU23 Puesto de verificación', 'Deja de ser evaluable al dar de baja una pregunta.', 'Empresa CU23', FALSE),
    ('C25-PUE-01', 'CU25 Coordinador de Proyectos', 'Puesto evaluable: todas sus competencias tienen factores válidos.', 'Consultora CU25', FALSE),
    ('C25-PUE-02', 'CU25 Arquitecto de Software', 'Puesto NO evaluable (flujo 9.A).', 'Consultora CU25', FALSE),
    ('C26-PUE-01', 'CU26 Analista de Datos', 'Soporte de los cuestionarios del CU 26.', 'Datos CU26 S.R.L.', FALSE),
    ('C28-PUE-01', 'CU28 Jefe de Operaciones', 'Soporte de las evaluaciones del orden de mérito.', 'Logística CU28 S.A.', FALSE);

INSERT INTO puesto_competencia (puesto_id, competencia_id, ponderacion_minima)
SELECT p.id, c.id, v.ponderacion
FROM (VALUES
    ('C01-PUE-01', 'C01-COMP-01', 5.00),
    ('C08-PUE-01', 'C08-COMP-01', 6.00),
    ('C08-PUE-02', 'C08-COMP-01', 7.00),
    ('C08-PUE-03', 'C08-COMP-01', 8.00),
    ('C09-PUE-01', 'C09-COMP-01', 5.00),
    ('C23-PUE-01', 'C23-COMP-01', 5.00),
    ('C25-PUE-01', 'C25-COMP-01', 6.50),
    ('C25-PUE-01', 'C25-COMP-02', 5.00),
    ('C25-PUE-02', 'C25-COMP-01', 7.00),
    ('C25-PUE-02', 'C25-COMP-03', 8.00),
    ('C25-PUE-02', 'C25-COMP-04', 6.00),
    ('C26-PUE-01', 'C26-COMP-01', 6.00),
    ('C26-PUE-01', 'C26-COMP-02', 5.00),
    ('C28-PUE-01', 'C28-COMP-01', 7.00),
    ('C28-PUE-01', 'C28-COMP-02', 6.00)
) AS v(puesto, competencia, ponderacion)
JOIN puesto p ON p.codigo = v.puesto
JOIN competencia c ON c.codigo = v.competencia;

-- =============================================================================
-- FACTORES
-- =============================================================================
INSERT INTO factor (competencia_id, codigo, nombre, orden, descripcion, eliminado)
SELECT c.id, v.codigo, v.nombre, v.orden, v.descripcion, FALSE
FROM (VALUES
    ('C01-COMP-01', 'C01-FAC-01', 'CU01 Factor de autenticación', 1, 'Soporte del cuestionario de login.'),
    -- CU 16
    ('C16-COMP-01', 'C16-FAC-01', 'CU16 Escucha activa', 1, 'Atender y comprender lo que plantea el cliente.'),
    ('C16-COMP-01', 'C16-FAC-02', 'CU16 Empatía', 2, 'Ponerse en el lugar del cliente.'),
    ('C16-COMP-02', 'C16-FAC-03', 'CU16 Cierre de ventas', 1, 'Concretar la operación comercial.'),
    ('C16-COMP-02', 'C16-FAC-04', 'CU16 Prospección', 2, 'Búsqueda de nuevos clientes.'),
    ('C16-COMP-02', 'C16-FAC-05', 'CU16 Factor a modificar', 3, 'Usalo para la rama Modificar.'),
    ('C16-COMP-02', 'C16-FAC-06', 'CU16 Factor a eliminar', 4, 'Usalo para la rama Eliminar.'),
    -- CU 17
    ('C17-COMP-01', 'C17-FAC-01', 'CU17 Factor existente', 1, 'Ocupa el orden 1 de CU17 Liderazgo.'),
    ('C17-COMP-01', 'C17-FAC-02', 'CU17 Motivación', 2, 'Ocupa el orden 2 de CU17 Liderazgo.'),
    -- CU 18
    ('C18-COMP-01', 'C18-FAC-01', 'CU18 Planificación', 1, 'Definición de tareas y plazos.'),
    ('C18-COMP-01', 'C18-FAC-02', 'CU18 Priorización', 2, 'Factor a modificar en las pruebas.'),
    ('C18-COMP-02', 'C18-FAC-03', 'CU18 Originalidad', 1, 'Ocupa el orden 1 de CU18 Creatividad.'),
    -- CU 19
    ('C19-COMP-01', 'C19-FAC-01', 'CU19 Factor sin preguntas', 1, 'Baja simple.'),
    ('C19-COMP-01', 'C19-FAC-02', 'CU19 Factor con preguntas', 2, 'Tiene 2 preguntas activas: verifica la baja en cascada.'),
    ('C19-COMP-01', 'C19-FAC-03', 'CU19 Factor para cancelar', 3, 'Para la rama Cancelar.'),
    -- CU 20
    ('C20-COMP-01', 'C20-FAC-01', 'CU20 Colaboración', 1, 'Ayuda mutua entre compañeros.'),
    ('C20-COMP-01', 'C20-FAC-02', 'CU20 Comunicación grupal', 2, 'Intercambio de información en el equipo.'),
    ('C20-COMP-02', 'C20-FAC-03', 'CU20 Flexibilidad', 1, 'Aceptación de cambios.'),
    -- CU 21
    ('C21-COMP-01', 'C21-FAC-01', 'CU21 Cumplimiento de metas', 1, 'Tiene una pregunta existente (duplicados).'),
    ('C21-COMP-01', 'C21-FAC-02', 'CU21 Iniciativa', 2, 'Sin preguntas.'),
    ('C21-COMP-02', 'C21-FAC-03', 'CU21 Honestidad', 1, 'Sin preguntas.'),
    -- CU 22
    ('C22-COMP-01', 'C22-FAC-01', 'CU22 Resolución de problemas', 1, 'Tiene la pregunta a modificar y su vecina.'),
    -- CU 23
    ('C23-COMP-01', 'C23-FAC-01', 'CU23 Puntualidad', 1, 'Tiene exactamente 2 preguntas activas.'),
    -- CU 25
    ('C25-COMP-01', 'C25-FAC-01', 'CU25 Cronogramas', 1, '2 preguntas: factor evaluable.'),
    ('C25-COMP-01', 'C25-FAC-02', 'CU25 Presupuestos', 2, '1 pregunta: factor no evaluable.'),
    ('C25-COMP-02', 'C25-FAC-03', 'CU25 Expresión oral', 1, '2 preguntas: factor evaluable.'),
    ('C25-COMP-04', 'C25-FAC-04', 'CU25 Confidencialidad', 1, '1 pregunta: factor no evaluable.'),
    -- CU 26
    ('C26-COMP-01', 'C26-FAC-01', 'CU26 Probabilidad', 1, 'Cálculo de probabilidades.'),
    ('C26-COMP-01', 'C26-FAC-02', 'CU26 Inferencia', 2, 'Estimación y pruebas de hipótesis.'),
    ('C26-COMP-02', 'C26-FAC-03', 'CU26 Gráficos', 1, 'Elección del gráfico adecuado.'),
    -- CU 28
    ('C28-COMP-01', 'C28-FAC-01', 'CU28 Procesos', 1, 'Mejora de procesos operativos.'),
    ('C28-COMP-02', 'C28-FAC-02', 'CU28 Conducción', 1, 'Conducción del equipo.'),
    -- CU 30 y CU 31
    ('C30-COMP-01', 'C30-FAC-01', 'CU30 Atención al detalle', 1, 'Revisión minuciosa del trabajo.'),
    ('C31-COMP-01', 'C31-FAC-01', 'CU31 Persuasión', 1, 'Convencer con argumentos.')
) AS v(competencia, codigo, nombre, orden, descripcion)
JOIN competencia c ON c.codigo = v.competencia;

-- =============================================================================
-- OPCIONES DE RESPUESTA (cada CU tiene las suyas)
-- =============================================================================
SELECT pg_temp.seed_opcion('CU01_VF', 'Verdadero o falso (CU 01).', ARRAY['Verdadero', 'Falso']);
SELECT pg_temp.seed_opcion('CU19_VF', 'Verdadero o falso (CU 19).', ARRAY['Verdadero', 'Falso']);
SELECT pg_temp.seed_opcion('CU20_VF', 'Verdadero o falso (CU 20).', ARRAY['Verdadero', 'Falso']);
SELECT pg_temp.seed_opcion('CU20_ESCALA', 'Escala de cinco niveles (CU 20).', ARRAY['Malo', 'Regular', 'Bueno', 'Muy bueno', 'Excelente']);
SELECT pg_temp.seed_opcion('CU21_VF', 'Verdadero o falso (CU 21).', ARRAY['Verdadero', 'Falso']);
SELECT pg_temp.seed_opcion('CU21_ESCALA', 'Escala de cinco niveles (CU 21).', ARRAY['Malo', 'Regular', 'Bueno', 'Muy bueno', 'Excelente']);
SELECT pg_temp.seed_opcion('CU22_VF', 'Verdadero o falso (CU 22).', ARRAY['Verdadero', 'Falso']);
SELECT pg_temp.seed_opcion('CU22_ESCALA', 'Escala de cinco niveles (CU 22).', ARRAY['Malo', 'Regular', 'Bueno', 'Muy bueno', 'Excelente']);
SELECT pg_temp.seed_opcion('CU23_VF', 'Verdadero o falso (CU 23).', ARRAY['Verdadero', 'Falso']);
-- CU 24 · gestión de opciones de respuesta
SELECT pg_temp.seed_opcion('CU24_SATISFACCION', 'Nivel de satisfacción del encuestado.', ARRAY['Muy insatisfecho', 'Insatisfecho', 'Neutral', 'Satisfecho', 'Muy satisfecho']);
SELECT pg_temp.seed_opcion('CU24_FRECUENCIA', 'Frecuencia con que ocurre una conducta.', ARRAY['Nunca', 'A veces', 'Siempre']);
SELECT pg_temp.seed_opcion('CU24_ACUERDO', 'Grado de acuerdo con una afirmación.', ARRAY['En desacuerdo', 'De acuerdo']);
SELECT pg_temp.seed_opcion('CU24_A_MODIFICAR', 'Opción para la rama Modificar.', ARRAY['Opción A', 'Opción B']);
SELECT pg_temp.seed_opcion('CU24_A_ELIMINAR', 'Opción sin uso para la rama Eliminar.', ARRAY['Sí', 'No']);
SELECT pg_temp.seed_opcion('CU25_VF', 'Verdadero o falso (CU 25).', ARRAY['Verdadero', 'Falso']);
SELECT pg_temp.seed_opcion('CU26_ESCALA', 'Escala de tres niveles (CU 26).', ARRAY['Malo', 'Bueno', 'Excelente']);
SELECT pg_temp.seed_opcion('CU28_VF', 'Verdadero o falso (CU 28).', ARRAY['Verdadero', 'Falso']);
-- CU 29 · alta de opción de respuesta (nombre duplicado)
SELECT pg_temp.seed_opcion('CU29_EXISTENTE', 'Sirve para probar el nombre duplicado.', ARRAY['Sí', 'No']);
-- CU 30 · modificar opción de respuesta
SELECT pg_temp.seed_opcion('CU30_ESCALA', 'Escala de cinco niveles (CU 30).', ARRAY['Malo', 'Regular', 'Bueno', 'Muy bueno', 'Excelente']);
-- CU 31 · baja de opción de respuesta
SELECT pg_temp.seed_opcion('CU31_SIN_USO', 'Sin preguntas: se puede eliminar.', ARRAY['Sí', 'No']);
SELECT pg_temp.seed_opcion('CU31_EN_USO', 'Usada por una pregunta activa: no se puede eliminar.', ARRAY['Sí', 'No']);
SELECT pg_temp.seed_opcion('CU31_PARA_CANCELAR', 'Sin preguntas: para la rama Cancelar.', ARRAY['Sí', 'No']);
SELECT pg_temp.seed_opcion('CU31_USO_ELIMINADO', 'Solo la usa una pregunta dada de baja: se puede eliminar.', ARRAY['Sí', 'No']);

-- =============================================================================
-- PREGUNTAS
-- =============================================================================
-- CU 01
SELECT pg_temp.seed_pregunta('C01-FAC-01', 'CU01_VF', 'CU01 Pregunta 1', '¿Leíste las instrucciones antes de comenzar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C01-FAC-01', 'CU01_VF', 'CU01 Pregunta 2', '¿Respondés con sinceridad?', ARRAY[10, 0]);
-- CU 19 (el factor con preguntas y el factor para cancelar)
SELECT pg_temp.seed_pregunta('C19-FAC-02', 'CU19_VF', 'CU19 Contraseñas seguras', '¿Usás contraseñas distintas para cada sistema?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C19-FAC-02', 'CU19_VF', 'CU19 Phishing', '¿Verificás el remitente antes de abrir un enlace?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C19-FAC-03', 'CU19_VF', 'CU19 Copias de seguridad', '¿Hacés copias de seguridad periódicas?', ARRAY[10, 0]);
-- CU 20 (14 preguntas: alcanza para paginar de a 10)
SELECT pg_temp.seed_pregunta('C20-FAC-01', 'CU20_VF', 'CU20 Ayuda a compañeros', '¿Ofrecés ayuda cuando un compañero se atrasa?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-01', 'CU20_VF', 'CU20 Comparte información', '¿Compartís la información útil con el equipo?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_ESCALA', 'CU20 Reuniones efectivas', '¿Cómo calificás tu participación en las reuniones?', ARRAY[0, 2.5, 5, 7.5, 10]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_VF', 'CU20 Relleno 01', '¿Relleno 01 para paginar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_VF', 'CU20 Relleno 02', '¿Relleno 02 para paginar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_VF', 'CU20 Relleno 03', '¿Relleno 03 para paginar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_VF', 'CU20 Relleno 04', '¿Relleno 04 para paginar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_VF', 'CU20 Relleno 05', '¿Relleno 05 para paginar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_VF', 'CU20 Relleno 06', '¿Relleno 06 para paginar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-02', 'CU20_VF', 'CU20 Relleno 07', '¿Relleno 07 para paginar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-03', 'CU20_VF', 'CU20 Cambios de prioridad', '¿Te adaptás rápido cuando cambian las prioridades?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-03', 'CU20_VF', 'CU20 Pregunta a modificar', '¿Aceptás nuevas formas de trabajo?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-03', 'CU20_VF', 'CU20 Pregunta a eliminar', '¿Proponés cambios cuando algo no funciona?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C20-FAC-03', 'CU20_VF', 'CU20 Pregunta inactiva', '¿Esta pregunta está inactiva?', ARRAY[10, 0], NULL, FALSE);
-- CU 21 (pregunta existente para los duplicados)
SELECT pg_temp.seed_pregunta('C21-FAC-01', 'CU21_VF', 'CU21 Pregunta existente', '¿Cumplís los objetivos asignados en tiempo y forma?', ARRAY[10, 0]);
-- CU 22 (la pregunta a modificar y su vecina, en el mismo factor)
SELECT pg_temp.seed_pregunta('C22-FAC-01', 'CU22_ESCALA', 'CU22 Pregunta a modificar', '¿Analizás las causas de un problema antes de actuar?', ARRAY[0, 2.5, 5, 7.5, 10], 'Descripción original de la pregunta a modificar.');
SELECT pg_temp.seed_pregunta('C22-FAC-01', 'CU22_VF', 'CU22 Pregunta vecina', '¿Buscás alternativas antes de elegir una solución?', ARRAY[10, 0]);
-- CU 23 (exactamente 2 preguntas activas en el factor de CU23 Puesto de verificación)
SELECT pg_temp.seed_pregunta('C23-FAC-01', 'CU23_VF', 'CU23 Pregunta a eliminar', '¿Llegás puntual a las reuniones?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C23-FAC-01', 'CU23_VF', 'CU23 Pregunta a conservar', '¿Avisás con anticipación cuando no podés asistir?', ARRAY[10, 0]);
-- CU 25
SELECT pg_temp.seed_pregunta('C25-FAC-01', 'CU25_VF', 'CU25 Hitos', '¿Definís hitos verificables en tus cronogramas?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C25-FAC-01', 'CU25_VF', 'CU25 Camino crítico', '¿Identificás el camino crítico de un proyecto?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C25-FAC-02', 'CU25_VF', 'CU25 Desvíos de costo', '¿Controlás los desvíos de costo semanalmente?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C25-FAC-03', 'CU25_VF', 'CU25 Presentaciones', '¿Preparás tus presentaciones con anticipación?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C25-FAC-03', 'CU25_VF', 'CU25 Escucha', '¿Confirmás que te entendieron al explicar algo?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C25-FAC-04', 'CU25_VF', 'CU25 Información sensible', '¿Resguardás la información confidencial del cliente?', ARRAY[10, 0]);
-- CU 26 (el enunciado empieza con el factor, para poder seguir el cálculo de puntajes)
SELECT pg_temp.seed_pregunta('C26-FAC-01', 'CU26_ESCALA', 'CU26 Eventos', 'Probabilidad: ¿cómo calculás la probabilidad de eventos independientes?', ARRAY[0, 6, 10]);
SELECT pg_temp.seed_pregunta('C26-FAC-01', 'CU26_ESCALA', 'CU26 Distribuciones', 'Probabilidad: ¿cómo elegís la distribución adecuada para un fenómeno?', ARRAY[0, 6, 10]);
SELECT pg_temp.seed_pregunta('C26-FAC-02', 'CU26_ESCALA', 'CU26 Intervalos', 'Inferencia: ¿cómo interpretás un intervalo de confianza?', ARRAY[0, 6, 10]);
SELECT pg_temp.seed_pregunta('C26-FAC-02', 'CU26_ESCALA', 'CU26 Hipótesis', 'Inferencia: ¿cómo planteás una prueba de hipótesis?', ARRAY[0, 6, 10]);
SELECT pg_temp.seed_pregunta('C26-FAC-03', 'CU26_ESCALA', 'CU26 Tipo de gráfico', 'Gráficos: ¿cómo elegís el tipo de gráfico para comparar categorías?', ARRAY[0, 6, 10]);
SELECT pg_temp.seed_pregunta('C26-FAC-03', 'CU26_ESCALA', 'CU26 Escalas', 'Gráficos: ¿cómo evitás que la escala de un eje distorsione los datos?', ARRAY[0, 6, 10]);
-- CU 28
SELECT pg_temp.seed_pregunta('C28-FAC-01', 'CU28_VF', 'CU28 Indicadores', '¿Medís los procesos con indicadores?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C28-FAC-01', 'CU28_VF', 'CU28 Mejora continua', '¿Aplicás ciclos de mejora continua?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C28-FAC-02', 'CU28_VF', 'CU28 Delegación', '¿Delegás tareas según las fortalezas de cada uno?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C28-FAC-02', 'CU28_VF', 'CU28 Retroalimentación', '¿Das retroalimentación periódica al equipo?', ARRAY[10, 0]);
-- CU 30 (usa la opción a modificar: sus ponderaciones deben conservarse)
SELECT pg_temp.seed_pregunta('C30-FAC-01', 'CU30_ESCALA', 'CU30 Revisa su trabajo', '¿Con qué nivel revisás tu trabajo antes de entregarlo?', ARRAY[0, 2.5, 5, 7.5, 10]);
-- CU 31
SELECT pg_temp.seed_pregunta('C31-FAC-01', 'CU31_EN_USO', 'CU31 Pregunta en uso', '¿Preparás argumentos antes de negociar?', ARRAY[10, 0]);
SELECT pg_temp.seed_pregunta('C31-FAC-01', 'CU31_USO_ELIMINADO', 'CU31 Pregunta eliminada', '¿Esta pregunta fue dada de baja?', ARRAY[10, 0], NULL, TRUE, TRUE);

-- =============================================================================
-- EVALUACIONES Y CUESTIONARIOS
-- =============================================================================

-- ---------------------------------------------------------------------------
-- CU 01 · Autenticar usuario (un cuestionario por rama del login de candidato)
-- ---------------------------------------------------------------------------
SELECT pg_temp.seed_evaluacion('C01-PUE-01', 'SEED-CU01', LOCALTIMESTAMP - INTERVAL '1 day');
-- 101 Benítez: ACTIVO → login exitoso (99 accesos: se puede repetir).
SELECT pg_temp.seed_cuestionario('SEED-CU01', 101, 'CU01ACT1', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day');
-- 102 Acosta: EN_PROCESO → login exitoso y retoma.
SELECT pg_temp.seed_bloques(
    pg_temp.seed_cuestionario('SEED-CU01', 102, 'CU01PRC2', 'EN_PROCESO', LOCALTIMESTAMP - INTERVAL '1 day',
                              p_inicio => LOCALTIMESTAMP - INTERVAL '1 hour', p_accesos => 1),
    0);
-- 103 Ríos: COMPLETO → login rechazado.
SELECT pg_temp.seed_cuestionario('SEED-CU01', 103, 'CU01CMP3', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '1 day',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '20 hours', p_fin => LOCALTIMESTAMP - INTERVAL '19 hours',
                                 p_accesos => 1, p_puntaje => 10);
SELECT pg_temp.seed_resultado('CU01CMP3', 'C01-COMP-01', 10);
-- 104 Duarte: ACTIVO con los 3 accesos ya usados → el próximo login lo pasa a INCOMPLETO.
SELECT pg_temp.seed_cuestionario('SEED-CU01', 104, 'CU01MAX4', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day',
                                 p_accesos => 3, p_max_accesos => 3);
-- 105 Escobar: candidato dado de baja con cuestionario ACTIVO → login rechazado.
SELECT pg_temp.seed_cuestionario('SEED-CU01', 105, 'CU01DEL5', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day');
-- 106 Ferreyra (LE): INCOMPLETO → login rechazado.
SELECT pg_temp.seed_cuestionario('SEED-CU01', 106, 'CU01INC6', 'INCOMPLETO', LOCALTIMESTAMP - INTERVAL '1 day',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '20 hours', p_accesos => 2);
-- 107 Godoy: sin cuestionario.

-- ---------------------------------------------------------------------------
-- CU 25 · Evaluar candidatos (candidatos que ya tienen cuestionario)
-- ---------------------------------------------------------------------------
SELECT pg_temp.seed_evaluacion('C25-PUE-01', 'SEED-CU25', LOCALTIMESTAMP - INTERVAL '2 days');
-- 2504 Juárez: ACTIVO → flujo 6.A.
SELECT pg_temp.seed_cuestionario('SEED-CU25', 2504, 'CU25ACT4', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '2 days');
-- 2505 Kramer: EN_PROCESO → flujo 6.A.
SELECT pg_temp.seed_bloques(
    pg_temp.seed_cuestionario('SEED-CU25', 2505, 'CU25PRC5', 'EN_PROCESO', LOCALTIMESTAMP - INTERVAL '2 days',
                              p_inicio => LOCALTIMESTAMP - INTERVAL '1 hour', p_accesos => 1),
    0);
-- 2506 Luna: COMPLETO → se puede volver a evaluar.
SELECT pg_temp.seed_cuestionario('SEED-CU25', 2506, 'CU25CMP6', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '2 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '40 hours', p_fin => LOCALTIMESTAMP - INTERVAL '39 hours',
                                 p_accesos => 1, p_puntaje => 7.50);
SELECT pg_temp.seed_resultado('CU25CMP6', 'C25-COMP-01', 8.00);
SELECT pg_temp.seed_resultado('CU25CMP6', 'C25-COMP-02', 7.00);

-- ---------------------------------------------------------------------------
-- CU 26 · Completar cuestionario (6 preguntas → 3 bloques de 2)
-- ---------------------------------------------------------------------------
SELECT pg_temp.seed_evaluacion('C26-PUE-01', 'SEED-CU26', LOCALTIMESTAMP - INTERVAL '4 days');
-- 2601 Pereyra: ACTIVO → flujo principal completo.
SELECT pg_temp.seed_cuestionario('SEED-CU26', 2601, 'CU26FLJ1', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day');
-- 2602 Quinteros: ACTIVO → cálculo de puntajes (observación 3).
SELECT pg_temp.seed_cuestionario('SEED-CU26', 2602, 'CU26PTS2', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day');
-- 2603 Ramírez: ACTIVO → mismas preguntas al volver a entrar (observación 1).
SELECT pg_temp.seed_cuestionario('SEED-CU26', 2603, 'CU26RET3', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day');
-- 2604 Suárez: EN_PROCESO hace 3 días con 60 minutos para resolver → flujo 1.A.
SELECT pg_temp.seed_bloques(
    pg_temp.seed_cuestionario('SEED-CU26', 2604, 'CU26VNC4', 'EN_PROCESO', LOCALTIMESTAMP - INTERVAL '4 days',
                              p_inicio => LOCALTIMESTAMP - INTERVAL '3 days', p_accesos => 1, p_min_resolucion => 60),
    1);
-- 2605 Toledo: ACTIVO generado hace 3 días con 1440 minutos en ACTIVO → flujo 1.B.
SELECT pg_temp.seed_cuestionario('SEED-CU26', 2605, 'CU26SIN5', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '3 days',
                                 p_min_activo => 1440);
-- 2606 Urquiza: EN_PROCESO con el bloque 1 respondido → flujo 1.C (retoma en el bloque 2).
SELECT pg_temp.seed_bloques(
    pg_temp.seed_cuestionario('SEED-CU26', 2606, 'CU26REA6', 'EN_PROCESO', LOCALTIMESTAMP - INTERVAL '1 day',
                              p_inicio => LOCALTIMESTAMP - INTERVAL '1 hour', p_accesos => 1),
    1);
-- 2607 Vallejos: ACTIVO → flujo 2.A (Cancelar en las instrucciones).
SELECT pg_temp.seed_cuestionario('SEED-CU26', 2607, 'CU26CAN7', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day');
-- 2608 Werner: EN_PROCESO sin bloques respondidos → flujo 6.A (preguntas sin responder).
SELECT pg_temp.seed_bloques(
    pg_temp.seed_cuestionario('SEED-CU26', 2608, 'CU26VAL8', 'EN_PROCESO', LOCALTIMESTAMP - INTERVAL '1 day',
                              p_inicio => LOCALTIMESTAMP - INTERVAL '1 hour', p_accesos => 1),
    0);
-- 2609 Yáñez: ACTIVO con los 3 accesos usados → precondición de cantidad máxima de accesos.
SELECT pg_temp.seed_cuestionario('SEED-CU26', 2609, 'CU26MAX9', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '1 day',
                                 p_accesos => 3, p_max_accesos => 3);

-- ---------------------------------------------------------------------------
-- CU 28 · Emitir orden de mérito (mínimos: Gestión operativa 7, Liderazgo de equipos 6)
-- ---------------------------------------------------------------------------
-- Evaluación A (la más reciente): todos los casos del reporte.
SELECT pg_temp.seed_evaluacion('C28-PUE-01', 'SEED-CU28-A', LOCALTIMESTAMP - INTERVAL '10 days');
-- 2801 Quiroga: 9.50 / 8.50 → total 9.00, cumple (#1).
SELECT pg_temp.seed_cuestionario('SEED-CU28-A', 2801, 'CU28A001', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '10 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '9 days', p_fin => LOCALTIMESTAMP - INTERVAL '9 days' + INTERVAL '40 minutes',
                                 p_accesos => 1, p_puntaje => 9.00);
SELECT pg_temp.seed_resultado('CU28A001', 'C28-COMP-01', 9.50);
SELECT pg_temp.seed_resultado('CU28A001', 'C28-COMP-02', 8.50);
-- 2802 Ramos: 8.00 / 8.00 → total 8.00, cumple (empata con Sosa; va primero por apellido).
SELECT pg_temp.seed_cuestionario('SEED-CU28-A', 2802, 'CU28A002', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '10 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '8 days', p_fin => LOCALTIMESTAMP - INTERVAL '8 days' + INTERVAL '35 minutes',
                                 p_accesos => 2, p_puntaje => 8.00);
SELECT pg_temp.seed_resultado('CU28A002', 'C28-COMP-01', 8.00);
SELECT pg_temp.seed_resultado('CU28A002', 'C28-COMP-02', 8.00);
-- 2803 Sosa: 7.00 / 9.00 → total 8.00, cumple.
SELECT pg_temp.seed_cuestionario('SEED-CU28-A', 2803, 'CU28A003', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '10 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '8 days', p_fin => LOCALTIMESTAMP - INTERVAL '8 days' + INTERVAL '50 minutes',
                                 p_accesos => 1, p_puntaje => 8.00);
SELECT pg_temp.seed_resultado('CU28A003', 'C28-COMP-01', 7.00);
SELECT pg_temp.seed_resultado('CU28A003', 'C28-COMP-02', 9.00);
-- 2804 Torres: 5.50 / 9.00 → total 7.25, NO cumple (5.50 < 7).
SELECT pg_temp.seed_cuestionario('SEED-CU28-A', 2804, 'CU28A004', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '10 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '7 days', p_fin => LOCALTIMESTAMP - INTERVAL '7 days' + INTERVAL '45 minutes',
                                 p_accesos => 1, p_puntaje => 7.25);
SELECT pg_temp.seed_resultado('CU28A004', 'C28-COMP-01', 5.50);
SELECT pg_temp.seed_resultado('CU28A004', 'C28-COMP-02', 9.00);
-- 2805 Ulloa: ACTIVO.
SELECT pg_temp.seed_cuestionario('SEED-CU28-A', 2805, 'CU28A005', 'ACTIVO', LOCALTIMESTAMP - INTERVAL '10 days');
-- 2806 Vega: EN_PROCESO.
SELECT pg_temp.seed_bloques(
    pg_temp.seed_cuestionario('SEED-CU28-A', 2806, 'CU28A006', 'EN_PROCESO', LOCALTIMESTAMP - INTERVAL '10 days',
                              p_inicio => LOCALTIMESTAMP - INTERVAL '1 hour', p_accesos => 1),
    1);
-- 2807 Wagner: INCOMPLETO.
SELECT pg_temp.seed_cuestionario('SEED-CU28-A', 2807, 'CU28A007', 'INCOMPLETO', LOCALTIMESTAMP - INTERVAL '10 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '6 days', p_accesos => 3, p_max_accesos => 3);
-- 2808 Zapata: SIN_CONTESTAR (nunca ingresó).
SELECT pg_temp.seed_cuestionario('SEED-CU28-A', 2808, 'CU28A008', 'SIN_CONTESTAR', LOCALTIMESTAMP - INTERVAL '10 days');

-- Evaluación B (más antigua, mismo puesto): para elegir entre varias evaluaciones.
SELECT pg_temp.seed_evaluacion('C28-PUE-01', 'SEED-CU28-B', LOCALTIMESTAMP - INTERVAL '30 days');
-- 2809 Aguirre: 7.00 / 5.00 → total 6.00, NO cumple (5.00 < 6).
SELECT pg_temp.seed_cuestionario('SEED-CU28-B', 2809, 'CU28B009', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '30 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '29 days', p_fin => LOCALTIMESTAMP - INTERVAL '29 days' + INTERVAL '30 minutes',
                                 p_accesos => 1, p_puntaje => 6.00);
SELECT pg_temp.seed_resultado('CU28B009', 'C28-COMP-01', 7.00);
SELECT pg_temp.seed_resultado('CU28B009', 'C28-COMP-02', 5.00);
-- 2810 Bravo: 8.00 / 9.00 → total 8.50, cumple (#1 de esta evaluación).
SELECT pg_temp.seed_cuestionario('SEED-CU28-B', 2810, 'CU28B010', 'COMPLETO', LOCALTIMESTAMP - INTERVAL '30 days',
                                 p_inicio => LOCALTIMESTAMP - INTERVAL '28 days', p_fin => LOCALTIMESTAMP - INTERVAL '28 days' + INTERVAL '25 minutes',
                                 p_accesos => 1, p_puntaje => 8.50);
SELECT pg_temp.seed_resultado('CU28B010', 'C28-COMP-01', 8.00);
SELECT pg_temp.seed_resultado('CU28B010', 'C28-COMP-02', 9.00);
