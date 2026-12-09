package io.github.natank25.backend.architecture;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Arrays;

/** Reusable, package-parameterized architecture rules. */
final class ArchitectureRules {

    private ArchitectureRules() {}

    /**
     * Forbids the consumer packages from depending on connector implementations, i.e. classes in
     * any subpackage of {@code connectorsPackage}. Classes directly in {@code connectorsPackage}
     * (such as the connector contract) remain allowed.
     */
    static ArchRule consumersMustNotDependOnConnectorImplementations(
            String connectorsPackage, String... consumerPackages) {
        DescribedPredicate<JavaClass> connectorImplementations = resideInAPackage(connectorsPackage + "..")
                .and(DescribedPredicate.not(resideInAPackage(connectorsPackage)))
                .as("reside in a subpackage of '%s'", connectorsPackage);
        return noClasses()
                .that(resideInAnyPackage(withSubpackages(consumerPackages)))
                .should()
                .dependOnClassesThat(connectorImplementations);
    }

    /** Forbids the feature packages from depending on the runtime packages. */
    static ArchRule featuresMustNotDependOnRuntimePackages(String[] featurePackages, String[] runtimePackages) {
        return noClasses()
                .that(resideInAnyPackage(withSubpackages(featurePackages)))
                .should()
                .dependOnClassesThat(resideInAnyPackage(withSubpackages(runtimePackages)));
    }

    private static String[] withSubpackages(String... packages) {
        return Arrays.stream(packages).map(name -> name + "..").toArray(String[]::new);
    }
}
