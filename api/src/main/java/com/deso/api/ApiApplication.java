package com.deso.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import java.util.TimeZone;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ApiApplication {

	/**
	 * En Windows con zona "Argentina Standard Time" la JVM usa el alias heredado
	 * "America/Buenos_Aires", que el driver JDBC envía a PostgreSQL al conectar. La imagen
	 * postgres:16 ya no incluye los alias heredados de tzdata y rechaza la conexión
	 * (FATAL: invalid value for parameter "TimeZone"). Se fija el identificador canónico.
	 */
	static final String ZONA_HORARIA = "America/Argentina/Buenos_Aires";

	public static void main(String[] args) {
		TimeZone.setDefault(TimeZone.getTimeZone(ZONA_HORARIA));
		SpringApplication.run(ApiApplication.class, args);
	}

}
