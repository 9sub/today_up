package org.example.todayup.exception;

import org.springframework.http.HttpStatus;

public interface ExceptionCode {

    HttpStatus status();

    String code();

    String message();
}
