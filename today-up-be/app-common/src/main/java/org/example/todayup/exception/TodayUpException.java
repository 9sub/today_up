package org.example.todayup.exception;

public class TodayUpException extends RuntimeException {

    private final ExceptionCode exceptionCode;

    public TodayUpException(ExceptionCode exceptionCode) {
        super(exceptionCode.message());
        this.exceptionCode = exceptionCode;
    }

    public TodayUpException(ExceptionCode exceptionCode, String detail) {
        super(exceptionCode.message() + " " + detail);
        this.exceptionCode = exceptionCode;
    }

    public ExceptionCode exceptionCode() {
        return exceptionCode;
    }
}
