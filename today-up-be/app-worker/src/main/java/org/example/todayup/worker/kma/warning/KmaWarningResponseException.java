package org.example.todayup.worker.kma.warning;

/** 특보 응답을 끝까지 믿고 쓸 수 없을 때 던진다. 이때는 저장된 특보를 건드리지 않는다. */
public class KmaWarningResponseException extends RuntimeException {

    public KmaWarningResponseException(String message) {
        super(message);
    }

    public KmaWarningResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}
