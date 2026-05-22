package org.example.todayup.global;

import org.example.todayup.exception.ExceptionCode;
import org.example.todayup.exception.TodayUpException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(TodayUpException.class)
    public ResponseEntity<ExceptionResponse> handleTodayUpException(TodayUpException exception) {
        ExceptionCode code = exception.exceptionCode();
        return ResponseEntity
                .status(code.status())
                .body(new ExceptionResponse(code.code(), exception.getMessage()));
    }
}
