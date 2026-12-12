package com.deso.api.service.planilla;

/**
 * Interfaz objetivo del patrón <b>Adapter</b>: lo que los gestores necesitan para exportar una
 * planilla, sin depender de la librería que genera el archivo.
 *
 * <p>{@link com.deso.api.service.GestorEvaluacion} arma una {@link Planilla} con las claves de
 * ingreso (CU 25, pasos 15 a 17) y se la pasa a esta interfaz; {@link PlanillaXlsAdapter}
 * traduce esa llamada a la API de Apache POI. Cambiar de librería o de formato (por ejemplo,
 * .xlsx o CSV) es escribir otro adaptador.
 */
public interface ExportadorPlanilla {

    /** Genera el archivo de la planilla. */
    byte[] exportar(Planilla planilla);

    /** Tipo MIME del archivo que genera este exportador. */
    String tipoMime();
}
