-- =============================================================================
-- SCRIPT DE DATOS INICIALES (SEED) - ESQUEMA COMPLETO CON SNAPSHOTS
-- =============================================================================

-- Limpieza integral de todas las tablas y reinicio de secuencias
TRUNCATE TABLE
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
-- 1. CONSULTOR (2 registros: 1 activo para login y 1 inactivo para prueba)
-- Sin contraseñas: las credenciales de los consultores las validará LDAP.
-- =============================================================================
INSERT INTO consultor (username, nombre, apellido, email, activo, fecha_creacion)
VALUES
    ('ADMIN', 'Carlos', 'Gómez', 'carlos.gomez@capitalhumano.com', TRUE, CURRENT_TIMESTAMP),
    ('CONSULTOR2', 'Laura', 'Martínez', 'laura.martinez@capitalhumano.com', FALSE, CURRENT_TIMESTAMP);

-- =============================================================================
-- 2. CANDIDATO (4 registros: 3 activos y 1 dado de baja)
-- =============================================================================
INSERT INTO candidato (nro_candidato, apellido, nombre, tipo_documento, nro_documento, fecha_nacimiento, genero, nacionalidad, email, escolaridad, eliminado)
VALUES
    (1001, 'Pérez', 'Juan', 'DNI', '40123456', '1998-05-14', 'H', 'Argentina', 'juan.perez@mail.com', 'Universitario Completo', FALSE),
    (1002, 'López', 'María', 'DNI', '38987654', '1996-11-22', 'M', 'Argentina', 'maria.lopez@mail.com', 'Universitario En Curso', FALSE),
    (1003, 'Silva', 'Roberto', 'PP', 'AA998877', '1994-03-08', 'H', 'Uruguaya', 'roberto.silva@mail.com', 'Posgrado', FALSE),
    (1004, 'García', 'Ana', 'DNI', '42111222', '2000-07-30', 'M', 'Argentina', 'ana.garcia@mail.com', 'Terciario', TRUE);

-- =============================================================================
-- 3. PUESTO (2 registros)
-- =============================================================================
INSERT INTO puesto (codigo, nombre, descripcion, empresa, eliminado)
VALUES
    ('PUESTO-01', 'Desarrollador Java Senior', 'Desarrollo y mantenimiento de microservicios con Spring Boot y PostgreSQL.', 'Banco Litoral S.A.', FALSE),
    ('PUESTO-02', 'Líder de Proyecto TIC', 'Gestión integral de proyectos tecnológicos bajo estándares PMI.', 'TechSolutions Corp.', FALSE);

-- =============================================================================
-- 4. COMPETENCIA (3 registros: 2 técnicas y 1 actitudinal)
-- =============================================================================
INSERT INTO competencia (codigo, nombre, descripcion, tipo, eliminada)
VALUES
    ('COMP-01', 'Gestión de Proyectos', 'Capacidad para planificar, ejecutar y controlar proyectos de software.', 'TECNICA', FALSE),
    ('COMP-02', 'Ingeniería de Software y Backend', 'Dominio de arquitectura en capas, persistencia JPA y diseño OO.', 'TECNICA', FALSE),
    ('COMP-03', 'Lealtad', 'Compromiso e integridad profesional hacia el equipo y la organización.', 'ACTITUDINAL', FALSE);

-- =============================================================================
-- 5. PUESTO_COMPETENCIA (Ponderaciones mínimas de cada puesto)
-- Para probar el CU 25:
--   PUESTO-01 tiene competencias sin un factor con al menos 2 preguntas (flujo 9.A).
--   PUESTO-02 solo pide Gestión de Proyectos, evaluable con el factor FAC-01 (flujo principal).
-- =============================================================================
INSERT INTO puesto_competencia (puesto_id, competencia_id, ponderacion_minima)
VALUES
    (1, 1, 7.00),
    (1, 2, 8.50),
    (1, 3, 6.00),
    (2, 1, 6.50);

-- =============================================================================
-- 6. FACTOR (4 registros vinculados a las competencias)
-- =============================================================================
INSERT INTO factor (competencia_id, codigo, nombre, orden, descripcion, eliminado)
VALUES
    (1, 'FAC-01', 'Gestión del alcance', 1, 'Definición de requerimientos y estructura de desglose de trabajo (WBS).', FALSE),
    (1, 'FAC-02', 'Gestión del tiempo', 2, 'Secuenciación de actividades, camino crítico y Valor Ganado.', FALSE),
    (3, 'FAC-03', 'Credibilidad', 1, 'Confiabilidad e integridad en el cumplimiento de responsabilidades.', FALSE),
    (3, 'FAC-04', 'Compromiso', 2, 'Orientación al logro de objetivos colectivos.', FALSE);

-- =============================================================================
-- 7. OPCION_RESPUESTA (2 plantillas de respuestas)
-- =============================================================================
INSERT INTO opcion_respuesta (nombre, descripcion, eliminada)
VALUES
    ('VERDADERO_FALSO', 'Opciones dicotómicas de Verdadero o Falso.', FALSE),
    ('ESCALA_DESEMPENO', 'Escala valorativa de cinco niveles (Malo a Excelente).', FALSE);

-- =============================================================================
-- 8. ITEM_OPCION (Alternativas para cada plantilla)
-- =============================================================================
INSERT INTO item_opcion (opcion_respuesta_id, orden, descripcion)
VALUES
    -- Para VERDADERO_FALSO (id = 1)
    (1, 1, 'Verdadero'),
    (1, 2, 'Falso'),
    -- Para ESCALA_DESEMPENO (id = 2)
    (2, 1, 'Malo'),
    (2, 2, 'Regular'),
    (2, 3, 'Bueno'),
    (2, 4, 'Muy Bueno'),
    (2, 5, 'Excelente');

-- =============================================================================
-- 9. PREGUNTA (Banco de preguntas: 4 base y 28 adicionales)
-- =============================================================================
INSERT INTO pregunta (factor_id, opcion_respuesta_id, nombre, enunciado, descripcion, activa, eliminada)
VALUES
    (1, 1, 'WBS y Alcance', '¿La descomposición de estructura de trabajo (WBS) forma parte de la definición del alcance?', 'Evalúa conceptos base de PMBOK sobre alcance.', TRUE, FALSE),
    (1, 1, 'Línea Base Alcance', '¿Cuándo se define un alcance, debe definirse una línea base de los requerimientos?', 'Evalúa gestión de línea base.', TRUE, FALSE),
    (2, 2, 'Valor Ganado', '¿La metodología de Valor Ganado permite predecir cuánto dinero se gastará en un proyecto?', 'Evalúa control de costos y cronograma.', TRUE, FALSE),
    (3, 2, 'Identificación Profesional', '¿Con cuál de los siguientes niveles calificás tu cumplimiento íntegro de las tareas asignadas?', 'Evalúa credibilidad actitudinal.', TRUE, FALSE);

-- Preguntas adicionales (ids 5 a 32): alcanzan para probar la paginación del CU 20 (10 por
-- página) y el filtro por estado (4 inactivas). Las ponderaciones suman 10 (CU 21).
INSERT INTO pregunta (factor_id, opcion_respuesta_id, nombre, enunciado, descripcion, activa, eliminada)
VALUES
    (1, 1, 'Enunciado del alcance', '¿El enunciado del alcance del proyecto describe los entregables y los criterios de aceptación?', 'Evalúa el contenido del enunciado del alcance.', TRUE, FALSE),
    (1, 1, 'Regla del 100%', '¿La regla del 100% indica que la WBS debe incluir todo el trabajo del proyecto y nada más?', 'Evalúa la regla del 100% de la WBS.', TRUE, FALSE),
    (1, 1, 'Paquetes de trabajo', '¿Los paquetes de trabajo son el nivel más alto de la WBS?', 'Evalúa la estructura jerárquica de la WBS.', TRUE, FALSE),
    (1, 1, 'Diccionario de la WBS', '¿El diccionario de la WBS detalla la descripción y los responsables de cada componente?', 'Evalúa el uso del diccionario de la WBS.', TRUE, FALSE),
    (1, 1, 'Validación del alcance', '¿La validación del alcance consiste en la aceptación formal de los entregables por parte del cliente?', 'Evalúa el proceso de validación del alcance.', TRUE, FALSE),
    (1, 1, 'Corrupción del alcance', '¿Agregar funcionalidades sin control de cambios es una buena práctica para satisfacer al cliente?', 'Evalúa el control de cambios en el alcance.', TRUE, FALSE),
    (1, 2, 'Matriz de trazabilidad', '¿Cómo valora el uso de una matriz de trazabilidad para vincular cada requisito con sus entregables?', 'Evalúa la trazabilidad de requerimientos.', FALSE, FALSE),
    (2, 1, 'Camino crítico', '¿El camino crítico es la secuencia de actividades que determina la duración mínima del proyecto?', 'Evalúa el concepto de camino crítico.', TRUE, FALSE),
    (2, 1, 'Holgura total', '¿Las actividades del camino crítico tienen normalmente una holgura total de cero?', 'Evalúa el cálculo de holguras.', TRUE, FALSE),
    (2, 1, 'Compresión por intensificación', '¿La intensificación (crashing) reduce la duración agregando recursos a actividades críticas?', 'Evalúa técnicas de compresión del cronograma.', TRUE, FALSE),
    (2, 1, 'Ejecución rápida', '¿La ejecución rápida (fast tracking) consiste en eliminar actividades del cronograma?', 'Evalúa técnicas de compresión del cronograma.', TRUE, FALSE),
    (2, 1, 'Índice SPI', '¿Un SPI menor a 1 indica que el proyecto avanza más lento de lo planificado?', 'Evalúa la interpretación del índice de desempeño del cronograma.', TRUE, FALSE),
    (2, 2, 'Estimación por tres valores', '¿Cómo valora el uso de estimaciones optimista, más probable y pesimista (PERT) para actividades inciertas?', 'Evalúa técnicas de estimación de duraciones.', TRUE, FALSE),
    (2, 2, 'Diagrama de red', '¿Cómo valora construir un diagrama de red con las dependencias antes de fijar las fechas del cronograma?', 'Evalúa la secuenciación de actividades.', FALSE, FALSE),
    (3, 2, 'Cumplimiento de acuerdos', '¿Con qué frecuencia cumple usted los acuerdos asumidos con su equipo en los plazos pactados?', 'Evalúa el cumplimiento de compromisos.', TRUE, FALSE),
    (3, 2, 'Comunicación de errores', 'Cuando comete un error que afecta a otros, ¿con qué frecuencia lo comunica usted de inmediato?', 'Evalúa la transparencia ante errores propios.', TRUE, FALSE),
    (3, 2, 'Coherencia entre dichos y hechos', '¿En qué medida considera usted que sus acciones son coherentes con lo que comunica a su equipo?', 'Evalúa la coherencia personal.', TRUE, FALSE),
    (3, 1, 'Información confidencial', 'Cuando accede a información confidencial de la organización, usted la comparte solo con quienes están autorizados.', 'Evalúa el manejo de información confidencial.', TRUE, FALSE),
    (3, 1, 'Promesas sin respaldo', 'Cuando no puede cumplir un plazo, usted promete igualmente la entrega para evitar conflictos.', 'Evalúa la honestidad al asumir compromisos.', TRUE, FALSE),
    (3, 1, 'Reconocimiento del trabajo ajeno', 'Cuando presenta un resultado logrado en equipo, usted menciona el aporte de sus compañeros.', 'Evalúa la integridad profesional.', TRUE, FALSE),
    (3, 2, 'Confiabilidad ante el cliente', '¿Con qué frecuencia el cliente puede confiar en que usted entregará lo acordado sin necesidad de seguimiento?', 'Evalúa la confiabilidad frente a terceros.', FALSE, FALSE),
    (4, 2, 'Apoyo a compañeros', 'Cuando un compañero se atrasa en una tarea del equipo, ¿con qué frecuencia le ofrece usted su ayuda?', 'Evalúa la colaboración con el equipo.', TRUE, FALSE),
    (4, 2, 'Objetivos del área', '¿En qué medida conoce usted los objetivos de su área y orienta su trabajo hacia ellos?', 'Evalúa la alineación con objetivos colectivos.', TRUE, FALSE),
    (4, 2, 'Esfuerzo en momentos críticos', 'Ante una entrega crítica del equipo, ¿con qué frecuencia asume usted tareas adicionales para cumplirla?', 'Evalúa el compromiso en situaciones de presión.', TRUE, FALSE),
    (4, 1, 'Participación en reuniones', 'Cuando el equipo define metas, usted participa activamente con propuestas.', 'Evalúa la participación en la definición de metas.', TRUE, FALSE),
    (4, 1, 'Prioridad individual', 'Cuando su tarea individual entra en conflicto con una meta del equipo, usted prioriza siempre su tarea.', 'Evalúa la orientación a objetivos colectivos.', TRUE, FALSE),
    (4, 1, 'Mejora de procesos', 'Cuando detecta una forma de mejorar un proceso del equipo, usted la propone aunque no sea su responsabilidad.', 'Evalúa la proactividad orientada al equipo.', TRUE, FALSE),
    (4, 2, 'Permanencia ante dificultades', 'Cuando el proyecto atraviesa dificultades, ¿en qué medida mantiene usted su compromiso con los objetivos?', 'Evalúa la constancia del compromiso.', FALSE, FALSE);

-- =============================================================================
-- 10. PREGUNTA_ITEM_OPCION (Ponderación de cada ítem según la pregunta)
-- =============================================================================
INSERT INTO pregunta_item_opcion (pregunta_id, item_opcion_id, ponderacion)
VALUES
    -- Pregunta 1 (V/F)
    (1, 1, 10.00),
    (1, 2, 0.00),
    -- Pregunta 2 (V/F)
    (2, 1, 10.00),
    (2, 2, 0.00),
    -- Pregunta 3 (Escala Desempeño)
    (3, 3, 0.00),
    (3, 4, 3.00),
    (3, 5, 6.00),
    (3, 6, 8.50),
    (3, 7, 10.00),
    -- Pregunta 4 (Escala Desempeño)
    (4, 3, 0.00),
    (4, 4, 3.00),
    (4, 5, 6.00),
    (4, 6, 8.50),
    (4, 7, 10.00);

-- Ponderaciones de las preguntas adicionales (5 a 32)
INSERT INTO pregunta_item_opcion (pregunta_id, item_opcion_id, ponderacion)
VALUES
    -- Pregunta 5
    (5, 1, 10.00),
    (5, 2, 0.00),
    -- Pregunta 6
    (6, 1, 10.00),
    (6, 2, 0.00),
    -- Pregunta 7
    (7, 1, 0.00),
    (7, 2, 10.00),
    -- Pregunta 8
    (8, 1, 10.00),
    (8, 2, 0.00),
    -- Pregunta 9
    (9, 1, 10.00),
    (9, 2, 0.00),
    -- Pregunta 10
    (10, 1, 0.00),
    (10, 2, 10.00),
    -- Pregunta 11
    (11, 3, 0.00),
    (11, 4, 1.00),
    (11, 5, 2.00),
    (11, 6, 3.00),
    (11, 7, 4.00),
    -- Pregunta 12
    (12, 1, 10.00),
    (12, 2, 0.00),
    -- Pregunta 13
    (13, 1, 10.00),
    (13, 2, 0.00),
    -- Pregunta 14
    (14, 1, 10.00),
    (14, 2, 0.00),
    -- Pregunta 15
    (15, 1, 0.00),
    (15, 2, 10.00),
    -- Pregunta 16
    (16, 1, 10.00),
    (16, 2, 0.00),
    -- Pregunta 17
    (17, 3, 0.00),
    (17, 4, 0.50),
    (17, 5, 1.50),
    (17, 6, 3.00),
    (17, 7, 5.00),
    -- Pregunta 18
    (18, 3, 0.00),
    (18, 4, 1.00),
    (18, 5, 2.00),
    (18, 6, 3.00),
    (18, 7, 4.00),
    -- Pregunta 19
    (19, 3, 0.00),
    (19, 4, 0.50),
    (19, 5, 1.50),
    (19, 6, 3.00),
    (19, 7, 5.00),
    -- Pregunta 20
    (20, 3, 0.00),
    (20, 4, 1.00),
    (20, 5, 2.00),
    (20, 6, 3.00),
    (20, 7, 4.00),
    -- Pregunta 21
    (21, 3, 0.00),
    (21, 4, 0.50),
    (21, 5, 1.50),
    (21, 6, 3.00),
    (21, 7, 5.00),
    -- Pregunta 22
    (22, 1, 10.00),
    (22, 2, 0.00),
    -- Pregunta 23
    (23, 1, 0.00),
    (23, 2, 10.00),
    -- Pregunta 24
    (24, 1, 10.00),
    (24, 2, 0.00),
    -- Pregunta 25
    (25, 3, 0.00),
    (25, 4, 1.00),
    (25, 5, 2.00),
    (25, 6, 3.00),
    (25, 7, 4.00),
    -- Pregunta 26
    (26, 3, 0.00),
    (26, 4, 0.50),
    (26, 5, 1.50),
    (26, 6, 3.00),
    (26, 7, 5.00),
    -- Pregunta 27
    (27, 3, 0.00),
    (27, 4, 1.00),
    (27, 5, 2.00),
    (27, 6, 3.00),
    (27, 7, 4.00),
    -- Pregunta 28
    (28, 3, 0.00),
    (28, 4, 0.50),
    (28, 5, 1.50),
    (28, 6, 3.00),
    (28, 7, 5.00),
    -- Pregunta 29
    (29, 1, 10.00),
    (29, 2, 0.00),
    -- Pregunta 30
    (30, 1, 0.00),
    (30, 2, 10.00),
    -- Pregunta 31
    (31, 1, 10.00),
    (31, 2, 0.00),
    -- Pregunta 32
    (32, 3, 0.00),
    (32, 4, 1.00),
    (32, 5, 2.00),
    (32, 6, 3.00),
    (32, 7, 4.00);

-- =============================================================================
-- 11. EVALUACION
-- =============================================================================
INSERT INTO evaluacion (consultor_id, puesto_id, fecha_creacion, version_modelo, nombre_archivo_excel)
VALUES
    (1, 1, CURRENT_TIMESTAMP, 'v1.0-2026', '2026-10-29-10-00-DesarrolladorJavaSenior.xls');

-- =============================================================================
-- 13. MODELO_EVALUACION (Snapshot raíz de la evaluación 1)
-- =============================================================================
INSERT INTO modelo_evaluacion (evaluacion_id, fecha_congelamiento, version)
VALUES
    (1, CURRENT_TIMESTAMP, 'v1.0-2026');

-- =============================================================================
-- 14. MODELO_COMPETENCIA (Snapshot de las competencias asociadas al puesto 1)
-- =============================================================================
INSERT INTO modelo_competencia (modelo_evaluacion_id, competencia_origen_id, codigo_snapshot, nombre_snapshot, tipo_snapshot, ponderacion_minima_snapshot)
VALUES
    (1, 1, 'COMP-01', 'Gestión de Proyectos', 'TECNICA', 7.00),
    (1, 3, 'COMP-03', 'Lealtad', 'ACTITUDINAL', 6.00);

-- =============================================================================
-- 15. MODELO_FACTOR (Snapshot de los factores)
-- =============================================================================
INSERT INTO modelo_factor (modelo_competencia_id, factor_origen_id, codigo_snapshot, nombre_snapshot, orden_snapshot)
VALUES
    (1, 1, 'FAC-01', 'Gestión del alcance', 1),
    (1, 2, 'FAC-02', 'Gestión del tiempo', 2),
    (2, 3, 'FAC-03', 'Credibilidad', 1);

-- =============================================================================
-- 16. MODELO_PREGUNTA (Snapshot de las preguntas)
-- =============================================================================
INSERT INTO modelo_pregunta (modelo_factor_id, pregunta_origen_id, nombre_snapshot, enunciado_snapshot, descripcion_snapshot)
VALUES
    (1, 1, 'WBS y Alcance', '¿La descomposición de estructura de trabajo (WBS) forma parte de la definición del alcance?', 'Evalúa conceptos base de PMBOK sobre alcance.'),
    (1, 2, 'Línea Base Alcance', '¿Cuándo se define un alcance, debe definirse una línea base de los requerimientos?', 'Evalúa gestión de línea base.'),
    (2, 3, 'Valor Ganado', '¿La metodología de Valor Ganado permite predecir cuánto dinero se gastará en un proyecto?', 'Evalúa control de costos y cronograma.'),
    (3, 4, 'Identificación Profesional', '¿Con cuál de los siguientes niveles calificás tu cumplimiento íntegro de las tareas asignadas?', 'Evalúa credibilidad actitudinal.');

-- =============================================================================
-- 17. MODELO_OPCION (Snapshot de opciones para las preguntas del modelo)
-- =============================================================================
INSERT INTO modelo_opcion (modelo_pregunta_id, item_opcion_origen_id, orden_snapshot, descripcion_snapshot, ponderacion_snapshot)
VALUES
    -- Pregunta 1
    (1, 1, 1, 'Verdadero', 10.00),
    (1, 2, 2, 'Falso', 0.00),
    -- Pregunta 2
    (2, 1, 1, 'Verdadero', 10.00),
    (2, 2, 2, 'Falso', 0.00),
    -- Pregunta 3
    (3, 3, 1, 'Malo', 0.00),
    (3, 5, 2, 'Bueno', 6.00),
    (3, 7, 3, 'Excelente', 10.00),
    -- Pregunta 4
    (4, 3, 1, 'Malo', 0.00),
    (4, 5, 2, 'Bueno', 6.00),
    (4, 7, 3, 'Excelente', 10.00);

-- =============================================================================
-- 18. CUESTIONARIO (3 cuestionarios para pruebas del CU 01 y CU 26)
-- =============================================================================
INSERT INTO cuestionario (
    evaluacion_id, candidato_id, clave_ingreso, estado,
    fecha_generacion, fecha_inicio, fecha_fin, ultimo_ingreso, fecha_cambio_estado,
    cantidad_accesos, cantidad_maxima_accesos, minutos_maximos_activo, minutos_maximos_resolucion,
    preguntas_por_bloque, puntaje_total
)
VALUES
    -- Cuestionario 1: ACTIVO (Juan Pérez - DNI 40123456 | Clave: A1B2C3D4) -> Login exitoso
    (1, 1, 'A1B2C3D4', 'ACTIVO', CURRENT_TIMESTAMP, NULL, NULL, NULL, CURRENT_TIMESTAMP, 0, 3, 1440, 60, 2, NULL),

    -- Cuestionario 2: EN_PROCESO (María López - DNI 38987654 | Clave: E5F6G7H8) -> Login exitoso (retoma)
    (1, 2, 'E5F6G7H8', 'EN_PROCESO', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 1, 3, 1440, 60, 2, NULL),

    -- Cuestionario 3: COMPLETO (Roberto Silva - PP AA998877 | Clave: Z9Y8X7W6) -> Login rechazado (cerrado)
    (1, 3, 'Z9Y8X7W6', 'COMPLETO', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 1, 3, 1440, 60, 2, 8.50);

-- =============================================================================
-- 19. BLOQUE_CUESTIONARIO (Para el cuestionario 2 EN_PROCESO)
-- =============================================================================
INSERT INTO bloque_cuestionario (cuestionario_id, numero, completado, fecha_completado)
VALUES
    (2, 1, TRUE, CURRENT_TIMESTAMP),
    (2, 2, FALSE, NULL);

-- =============================================================================
-- 20. PREGUNTA_CUESTIONARIO (Asociadas a los bloques y vinculadas a modelo_pregunta)
-- =============================================================================
INSERT INTO pregunta_cuestionario (bloque_cuestionario_id, modelo_pregunta_id, orden, enunciado_snapshot, respondida)
VALUES
    (1, 1, 1, '¿La descomposición de estructura de trabajo (WBS) forma parte de la definición del alcance?', TRUE),
    (1, 2, 2, '¿Cuándo se define un alcance, debe definirse una línea base de los requerimientos?', TRUE),
    (2, 3, 1, '¿La metodología de Valor Ganado permite predecir cuánto dinero se gastará en un proyecto?', FALSE),
    (2, 4, 2, '¿Con cuál de los siguientes niveles calificás tu cumplimiento íntegro de las tareas asignadas?', FALSE);

-- =============================================================================
-- 21. OPCION_CUESTIONARIO (Vinculadas a pregunta_cuestionario y modelo_opcion)
-- =============================================================================
INSERT INTO opcion_cuestionario (pregunta_cuestionario_id, modelo_opcion_id, orden, descripcion_snapshot, ponderacion_snapshot)
VALUES
    -- Pregunta Cuestionario 1
    (1, 1, 1, 'Verdadero', 10.00),
    (1, 2, 2, 'Falso', 0.00),
    -- Pregunta Cuestionario 2
    (2, 3, 1, 'Verdadero', 10.00),
    (2, 4, 2, 'Falso', 0.00),
    -- Pregunta Cuestionario 3
    (3, 5, 1, 'Malo', 0.00),
    (3, 6, 2, 'Bueno', 6.00),
    (3, 7, 3, 'Excelente', 10.00),
    -- Pregunta Cuestionario 4
    (4, 8, 1, 'Malo', 0.00),
    (4, 9, 2, 'Bueno', 6.00),
    (4, 10, 3, 'Excelente', 10.00);

-- =============================================================================
-- 22. RESPUESTA_CANDIDATO (Respuestas marcadas en el Bloque 1 del Cuestionario 2)
-- =============================================================================
INSERT INTO respuesta_candidato (pregunta_cuestionario_id, opcion_cuestionario_id, fecha_respuesta)
VALUES
    (1, 1, CURRENT_TIMESTAMP),
    (2, 3, CURRENT_TIMESTAMP);

-- =============================================================================
-- 23. RESULTADO_COMPETENCIA (Puntajes por competencia del Cuestionario 3 COMPLETO)
-- =============================================================================
INSERT INTO resultado_competencia (cuestionario_id, modelo_competencia_id, puntaje_obtenido)
VALUES
    (3, 1, 9.00),
    (3, 2, 8.00);

-- Puntajes por factor del Cuestionario 3 (cada competencia es el promedio de sus factores)
INSERT INTO resultado_factor (resultado_competencia_id, modelo_factor_id, puntaje_obtenido)
VALUES
    (1, 1, 9.50),
    (1, 2, 8.50),
    (2, 3, 8.00);

-- =============================================================================
-- 24. REGISTRO_AUDITORIA
-- =============================================================================
INSERT INTO registro_auditoria (consultor_id, fecha_hora, accion, entidad, entidad_id, detalle)
VALUES
    (1, CURRENT_TIMESTAMP, 'ALTA', 'PUESTO', 1, 'Creación inicial del puesto Desarrollador Java Senior');
