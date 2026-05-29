package org.example.todayup.mountain.exception;

import org.example.todayup.exception.ExceptionCode;
import org.springframework.http.HttpStatus;

public enum MountainExceptionCode implements ExceptionCode {
    MOUNTAIN_NOT_FOUND(HttpStatus.NOT_FOUND, "MOUNTAIN_001", "산을 찾을 수 없습니다."),
    COURSE_NOT_FOUND(HttpStatus.NOT_FOUND, "MOUNTAIN_002", "코스를 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    MountainExceptionCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String message() {
        return message;
    }
}
