package org.example.todayup.dev;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/dev/safety-alerts")
@RequiredArgsConstructor
public class DevSafetyAlertController {

    private final DevSafetyAlertService devSafetyAlertService;

    @GetMapping
    public ResponseEntity<List<DevSafetyAlertResponse>> list() {
        return ResponseEntity.ok(devSafetyAlertService.list());
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return devSafetyAlertService.subscribe();
    }

    @PostMapping("/trigger")
    public ResponseEntity<DevSafetyAlertResponse> trigger(@RequestBody(required = false) DevSafetyAlertRequest request) {
        return ResponseEntity.ok(devSafetyAlertService.trigger(request));
    }
}
