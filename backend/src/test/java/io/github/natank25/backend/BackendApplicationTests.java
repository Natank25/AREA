package io.github.natank25.backend;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.api.system.PingController;
import io.github.natank25.backend.worker.ExecutionWorker;
import io.github.natank25.backend.worker.TriggerWorker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BackendApplicationTests {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private Environment environment;

    @Test
    void contextLoadsWithApiDefaultProfile() {
        assertThat(environment.getActiveProfiles()).isEmpty();
        assertThat(environment.getDefaultProfiles()).containsExactly("api");
        assertThat(applicationContext.getBeansOfType(PingController.class)).hasSize(1);
        assertThat(applicationContext.getBeansOfType(ExecutionWorker.class)).isEmpty();
        assertThat(applicationContext.getBeansOfType(TriggerWorker.class)).isEmpty();
    }
}
