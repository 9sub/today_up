package org.example.todayup.worker.warning;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.example.todayup.warning.domain.WarningLevel;
import org.example.todayup.worker.kma.warning.KmaWarningResponseException;
import org.example.todayup.worker.kma.warning.dto.WarningItem;

/**
 * 특보현황 응답을 {@link Warning}으로 바꾼다. 육상 특보만 남긴다.
 *
 * <p>읽지 못한 줄이 하나라도 있으면 응답 전체를 버린다. 그 줄만 빼면 실제로 내려진 특보가
 * 해제된 것처럼 처리되기 때문이다. 해제 예고만 예외로, 자유로운 글이라 읽지 못하면 "예고 없음"으로 둔다.
 */
public final class WarningMapper {

    private static final String LAND_PREFIX = "L";
    private static final Pattern REGION_ID = Pattern.compile("[A-Z]\\d{7}");
    private static final DateTimeFormatter KMA_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmm");
    // 예: "18일 늦은 오후(15시~18시),"
    private static final Pattern RELEASE_NOTICE =
            Pattern.compile("(\\d{1,2})일[^(]*\\(\\s*(\\d{1,2})시\\s*~\\s*(\\d{1,2})시\\s*\\)");

    private WarningMapper() {
    }

    public static List<Warning> toLandWarnings(List<WarningItem> items) {
        return items.stream()
                .filter(WarningMapper::isLand)
                .map(WarningMapper::toWarning)
                .toList();
    }

    private static boolean isLand(WarningItem item) {
        String regionId = item == null ? "" : trim(item.regionId());
        if (!REGION_ID.matcher(regionId).matches()) {
            throw new KmaWarningResponseException("Unknown region id: " + item);
        }
        return regionId.startsWith(LAND_PREFIX);
    }

    private static Warning toWarning(WarningItem item) {
        String type = trim(item.type());
        String regionName = trim(item.regionName());
        if (type.isEmpty() || regionName.isEmpty()) {
            throw new KmaWarningResponseException("Missing warning type or region name: " + item);
        }
        WarningLevel level = WarningLevel.fromKmaName(trim(item.level()))
                .orElseThrow(() -> new KmaWarningResponseException("Unknown warning level: " + item));
        LocalDateTime announcedAt = parseTime(item.announcedAt(), item);
        LocalDateTime effectiveAt = parseTime(item.effectiveAt(), item);
        TimeRange effective = level == WarningLevel.PRELIMINARY
                ? preliminaryRange(effectiveAt)
                : new TimeRange(effectiveAt, null);
        String releaseText = trim(item.releaseNotice()).replaceAll("[\\s,]+$", "");
        TimeRange release = releaseRange(releaseText, announcedAt);

        return new Warning(
                trim(item.regionId()),
                regionName,
                type,
                level,
                announcedAt,
                effective.from(),
                effective.to(),
                releaseText.isEmpty() ? null : releaseText,
                release == null ? null : release.from(),
                release == null ? null : release.to()
        );
    }

    /**
     * 예비특보의 발효 시각은 시간대를 뜻하는 약속된 값으로 온다.
     * 분이 59면 그 시각에 끝나는 3시간, 58이면 6시간이다(예: 02:59는 00시~03시, 17:58은 12시~18시).
     * 14:58만 예외로 12시~18시다.
     */
    private static TimeRange preliminaryRange(LocalDateTime value) {
        if (value.getHour() == 14 && value.getMinute() == 58) {
            return new TimeRange(value.withHour(12).withMinute(0), value.withHour(18).withMinute(0));
        }
        LocalDateTime end = value.withMinute(0).plusHours(1);
        return switch (value.getMinute()) {
            case 59 -> new TimeRange(end.minusHours(3), end);
            case 58 -> new TimeRange(end.minusHours(6), end);
            default -> new TimeRange(value, null);
        };
    }

    /** 해제 예고에는 달이 없다. 발표한 날보다 앞선 날짜면 다음 달로 본다. */
    private static TimeRange releaseRange(String text, LocalDateTime announcedAt) {
        Matcher matcher = RELEASE_NOTICE.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        int day = Integer.parseInt(matcher.group(1));
        int fromHour = Integer.parseInt(matcher.group(2));
        int untilHour = Integer.parseInt(matcher.group(3));
        if (fromHour > 24 || untilHour > 24) {
            return null;
        }
        YearMonth month = YearMonth.from(announcedAt);
        if (day < announcedAt.getDayOfMonth()) {
            month = month.plusMonths(1);
        }
        try {
            LocalDateTime date = month.atDay(day).atStartOfDay();
            LocalDateTime from = date.plusHours(fromHour);
            LocalDateTime until = date.plusHours(untilHour);
            return new TimeRange(from, until.isBefore(from) ? until.plusDays(1) : until);
        } catch (DateTimeException exception) {
            return null;
        }
    }

    private static LocalDateTime parseTime(String value, WarningItem item) {
        try {
            return LocalDateTime.parse(trim(value), KMA_TIME);
        } catch (DateTimeParseException exception) {
            throw new KmaWarningResponseException("Unreadable time: " + item, exception);
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private record TimeRange(LocalDateTime from, LocalDateTime to) {
    }
}
