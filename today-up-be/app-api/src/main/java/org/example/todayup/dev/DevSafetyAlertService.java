package org.example.todayup.dev;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class DevSafetyAlertService {

    private static final long SSE_TIMEOUT_MS = 30L * 60L * 1000L;

    private final AtomicLong sequence = new AtomicLong();
    private final List<DevSafetyAlertResponse> alerts = new CopyOnWriteArrayList<>();
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public List<DevSafetyAlertResponse> list() {
        return alerts.stream()
                .sorted(Comparator.comparing(DevSafetyAlertResponse::announcedAt).reversed())
                .toList();
    }

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        send(emitter, "ready", null);
        return emitter;
    }

    public DevSafetyAlertResponse trigger(DevSafetyAlertRequest request) {
        DevSafetyAlertResponse alert = new DevSafetyAlertResponse(
                sequence.incrementAndGet(),
                textOrDefault(request == null ? null : request.area(), "한라산"),
                textOrDefault(request == null ? null : request.type(), "강풍"),
                textOrDefault(request == null ? null : request.level(), "주의"),
                textOrDefault(request == null ? null : request.message(), "테스트 안전 특보가 발송되었습니다."),
                LocalDateTime.now()
        );
        alerts.add(alert);
        broadcast(alert);
        return alert;
    }

    private void broadcast(DevSafetyAlertResponse alert) {
        List<SseEmitter> failedEmitters = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            if (!send(emitter, "safety-alert", alert)) {
                failedEmitters.add(emitter);
            }
        }
        emitters.removeAll(failedEmitters);
    }

    private boolean send(SseEmitter emitter, String eventName, Object data) {
        try {
            SseEmitter.SseEventBuilder event = SseEmitter.event().name(eventName);
            if (data != null) {
                event.data(data);
            }
            emitter.send(event);
            return true;
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
            return false;
        }
    }

    private String textOrDefault(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value : defaultValue;
    }
}
