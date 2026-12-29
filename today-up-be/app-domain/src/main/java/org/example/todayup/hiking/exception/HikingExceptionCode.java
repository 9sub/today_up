package org.example.todayup.hiking.exception;

import org.example.todayup.exception.ExceptionCode;
import org.springframework.http.HttpStatus;

public enum HikingExceptionCode implements ExceptionCode {
    PLAN_NOT_FOUND(HttpStatus.NOT_FOUND, "HIKING_001", "산행을 찾을 수 없습니다."),
    CANDIDATE_NOT_FOUND(HttpStatus.NOT_FOUND, "HIKING_002", "후보를 찾을 수 없습니다."),
    NOT_HOST(HttpStatus.FORBIDDEN, "HIKING_003", "산행을 만든 사람만 할 수 있습니다."),
    NOT_PARTICIPANT(HttpStatus.UNAUTHORIZED, "HIKING_004", "이름을 먼저 입력해 주세요."),
    ALREADY_CONFIRMED(HttpStatus.CONFLICT, "HIKING_005", "이미 확정된 산행입니다."),
    PAST_CANDIDATE(HttpStatus.CONFLICT, "HIKING_006", "이미 지난 날짜입니다."),
    DUPLICATED_NAME(HttpStatus.CONFLICT, "HIKING_007", "이미 있는 이름입니다. 다른 이름을 적어 주세요."),
    DUPLICATED_CANDIDATE(HttpStatus.CONFLICT, "HIKING_008", "코스와 출발 시간이 같은 후보가 있습니다."),
    PLAN_FULL(HttpStatus.CONFLICT, "HIKING_009", "더 참여할 수 없습니다."),
    INVALID_TITLE(HttpStatus.BAD_REQUEST, "HIKING_010", "제목은 1자 이상 30자 이하로 적어 주세요."),
    INVALID_NAME(HttpStatus.BAD_REQUEST, "HIKING_011", "이름은 1자 이상 10자 이하로 적어 주세요."),
    INVALID_CANDIDATE_COUNT(HttpStatus.BAD_REQUEST, "HIKING_012", "후보는 2개 이상 5개 이하여야 합니다."),
    INVALID_CANDIDATE(HttpStatus.BAD_REQUEST, "HIKING_013", "코스와 1년 안의 출발 시간을 골라 주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    HikingExceptionCode(HttpStatus status, String code, String message) {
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
