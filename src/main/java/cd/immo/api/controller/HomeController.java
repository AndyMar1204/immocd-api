package cd.immo.api.controller;

import cd.immo.api.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class HomeController {
    private final AppProperties props;
    @GetMapping
    public ResponseEntity<?> home() {
        AppProperties.AppVersion version = props.version();
        return ResponseEntity.ok(version);
    }
}
