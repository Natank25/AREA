package io.github.natank25.backendfixtures;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UnexpectedExceptionTestController {

    @GetMapping("/test-error")
    public void fail() {
        throw new IllegalStateException("sensitive database credential");
    }
}
