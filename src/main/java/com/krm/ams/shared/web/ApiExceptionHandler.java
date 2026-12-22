package com.krm.ams.shared.web;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.krm.ams.catalog.CatalogNotFoundException;
import com.krm.ams.catalog.DuplicateCatalogEntryException;
import com.krm.ams.identity.DuplicateUserException;
import com.krm.ams.identity.UserNotFoundException;
import com.krm.ams.inventory.InsufficientStockException;
import com.krm.ams.inventory.StockEntryNotFoundException;
import com.krm.ams.lending.LoanNotFoundException;
import com.krm.ams.lending.ReservationNotFoundException;

/**
 * Maps domain exceptions raised by API controllers to RFC 9457 problem responses.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler({ CatalogNotFoundException.class, StockEntryNotFoundException.class,
			ReservationNotFoundException.class, LoanNotFoundException.class, UserNotFoundException.class })
	public ResponseEntity<ProblemDetail> handleNotFound(RuntimeException ex) {
		return problem(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler({ DuplicateCatalogEntryException.class, DuplicateUserException.class,
			InsufficientStockException.class, IllegalStateException.class })
	public ResponseEntity<ProblemDetail> handleConflict(RuntimeException ex) {
		return problem(HttpStatus.CONFLICT, ex.getMessage());
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ProblemDetail> handleBadRequest(IllegalArgumentException ex) {
		return problem(HttpStatus.BAD_REQUEST, ex.getMessage());
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ProblemDetail> handleUnreadable(HttpMessageNotReadableException ex) {
		return problem(HttpStatus.BAD_REQUEST, "Malformed or missing request body");
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
		Map<String, String> errors = new LinkedHashMap<>();
		ex.getBindingResult().getFieldErrors()
			.forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
		ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
		body.setTitle("Bad Request");
		body.setProperty("errors", errors);
		return ResponseEntity.badRequest().body(body);
	}

	private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
		ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
		body.setTitle(status.getReasonPhrase());
		body.setInstance(URI.create("about:blank"));
		return ResponseEntity.status(status).body(body);
	}

}
