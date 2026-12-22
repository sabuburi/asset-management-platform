package com.krm.ams.shared.web;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

/**
 * Formats instants for display in server-rendered pages using the server's time zone.
 */
@Component
public class FormatHelper {

	private final DateTimeFormatter dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
		.withZone(ZoneId.systemDefault());

	private final DateTimeFormatter date = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault());

	public String dt(Instant instant) {
		return instant == null ? "" : dateTime.format(instant);
	}

	public String date(Instant instant) {
		return instant == null ? "" : date.format(instant);
	}

}
