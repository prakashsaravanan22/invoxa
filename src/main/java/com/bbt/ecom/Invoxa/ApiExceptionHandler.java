package com.bbt.ecom.Invoxa;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class ApiExceptionHandler {
	@ExceptionHandler(ResponseStatusException.class)
	ResponseEntity<Map<String, String>> handleStatus(ResponseStatusException cause) {
		String detail = cause.getReason() != null ? cause.getReason() : cause.getStatusCode().toString();
		return ResponseEntity.status(cause.getStatusCode()).body(Map.of("detail", detail));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException cause) {
		String detail = cause.getBindingResult().getAllErrors().stream()
				.findFirst()
				.map(error -> error.getDefaultMessage())
				.orElse("Please check the submitted details.");
		return ResponseEntity.badRequest().body(Map.of("detail", detail));
	}
}
