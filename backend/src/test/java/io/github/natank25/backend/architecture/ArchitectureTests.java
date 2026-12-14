package io.github.natank25.backend.architecture;

import static io.github.natank25.backend.architecture.ArchitectureRules.consumersMustNotDependOnConnectorImplementations;
import static io.github.natank25.backend.architecture.ArchitectureRules.featuresMustNotDependOnRuntimePackages;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.EvaluationResult;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ArchitectureTests {

    private static final String BASE = "io.github.natank25.backend";
    private static final String[] FEATURES = {
        "auth",
        "connections",
        "catalog",
        "connectors",
        "workflow",
        "hooks",
        "execution",
        "admin",
        "notification",
        "common"
    };
    private static final String[] RUNTIMES = {"api", "worker"};

    private static final String CONNECTOR_FIXTURES = "io.github.natank25.backendfixtures.architecture.connectors";
    private static final String PROFILE_FIXTURES = "io.github.natank25.backendfixtures.architecture.profiles";

    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE);

    @Test
    void workflowAndExecutionDoNotDependOnConnectorImplementations() {
        consumersMustNotDependOnConnectorImplementations(BASE + ".connectors", BASE + ".workflow", BASE + ".execution")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void featurePackagesDoNotDependOnRuntimePackages() {
        featuresMustNotDependOnRuntimePackages(in(BASE, FEATURES), in(BASE, RUNTIMES))
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void connectorImplementationRuleRejectsViolatingFixture() {
        EvaluationResult result = consumersMustNotDependOnConnectorImplementations(
                        CONNECTOR_FIXTURES + ".connectors",
                        CONNECTOR_FIXTURES + ".workflow",
                        CONNECTOR_FIXTURES + ".execution")
                .evaluate(new ClassFileImporter().importPackages(CONNECTOR_FIXTURES));

        assertThat(result.hasViolation()).isTrue();
        assertThat(result.getFailureReport().getDetails())
                .anyMatch(detail -> detail.contains("ViolatingWorkflow"))
                .anyMatch(detail -> detail.contains("ViolatingExecution"))
                .noneMatch(detail -> detail.contains("AllowedWorkflow"));
    }

    @Test
    void runtimePackageRuleRejectsViolatingFixture() {
        EvaluationResult result = featuresMustNotDependOnRuntimePackages(
                        in(PROFILE_FIXTURES, "workflow"), in(PROFILE_FIXTURES, RUNTIMES))
                .evaluate(new ClassFileImporter().importPackages(PROFILE_FIXTURES));

        assertThat(result.hasViolation()).isTrue();
        assertThat(result.getFailureReport().getDetails())
                .anyMatch(detail -> detail.contains("ApiFixture"))
                .anyMatch(detail -> detail.contains("WorkerFixture"));
    }

    private static String[] in(String base, String... packages) {
        return Arrays.stream(packages).map(name -> base + "." + name).toArray(String[]::new);
    }
}
