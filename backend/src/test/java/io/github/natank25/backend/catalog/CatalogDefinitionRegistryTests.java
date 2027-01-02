package io.github.natank25.backend.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.catalog.CatalogResponse.ServiceDefinition;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.TriggerCapability;
import io.github.natank25.backend.testsupport.Catalogs;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CatalogDefinitionRegistryTests {

    private static final List<CatalogService> ALL_ENABLED = List.of(
            new CatalogService("area"),
            new CatalogService("deezer"),
            new CatalogService("google"),
            new CatalogService("timer"));

    private final CatalogDefinitionRegistry catalog = Catalogs.of(Catalogs.productionBeans());

    @Test
    void groupsTheRunnersByTheServiceOfTheirTypeKey() {
        CatalogResponse response = catalog.response(ALL_ENABLED);

        assertThat(response.services())
                .extracting(ServiceDefinition::key)
                .containsExactly("area", "deezer", "google", "timer");
        assertThat(service(response, "area").actions())
                .extracting(CapabilityDefinition::key)
                .containsExactly("area.manual");
        assertThat(service(response, "area").reactions())
                .extracting(CapabilityDefinition::key)
                .containsExactly("area.ai.classify", "area.ai.summarize", "area.notify");
        assertThat(service(response, "timer").actions())
                .extracting(CapabilityDefinition::key)
                .containsExactly("timer.every");
        assertThat(service(response, "timer").reactions()).isEmpty();
        assertThat(service(response, "google").actions()).isEmpty();
        assertThat(service(response, "google").requiresOauth()).isTrue();
        assertThat(service(response, "deezer").reactions())
                .extracting(CapabilityDefinition::key)
                .containsExactly("deezer.play_sound");
        assertThat(service(response, "deezer").requiresOauth()).isFalse();
        assertThat(service(response, "timer").requiresOauth()).isFalse();
        assertThat(service(response, "deezer").reactions().getFirst().outputs())
                .extracting(OutputDefinition::key)
                .containsExactly("preview_url", "title", "artist");
        assertThat(response.conditions()).extracting(CapabilityDefinition::key).containsExactly("area.contains");
        assertThat(response.loops()).isEmpty();

        CapabilityDefinition action = service(response, "timer").actions().getFirst();
        assertThat(action.category()).isEqualTo("timer");
        assertThat(action.type()).isEqualTo("action");
        assertThat(action.tags()).containsExactly("time", "schedule");

        CapabilityDefinition reaction = service(response, "area").reactions().getLast();
        assertThat(reaction.category()).isEqualTo("area");
        assertThat(reaction.type()).isEqualTo("reaction");
        assertThat(reaction.tags()).containsExactly("notification", "message");

        CapabilityDefinition condition = response.conditions().getFirst();
        assertThat(condition.category()).isEqualTo("area");
        assertThat(condition.type()).isEqualTo("condition");
        assertThat(condition.tags()).containsExactly("text", "comparison");
    }

    @Test
    void describesInputsAndOutputs() {
        CatalogResponse response = catalog.response(ALL_ENABLED);

        CapabilityDefinition notify = service(response, "area").reactions().getLast();
        assertThat(notify.parameters())
                .extracting(parameter -> parameter.key() + ":" + parameter.required())
                .containsExactly("title:true", "body:false");
        assertThat(notify.outputs()).extracting(OutputDefinition::key).containsExactly("notificationId");
        assertThat(notify.dynamicOutputs()).isFalse();

        CapabilityDefinition manual = service(response, "area").actions().getFirst();
        assertThat(manual.outputs()).isEmpty();
        assertThat(manual.dynamicOutputs()).isTrue();

        assertThat(service(response, "timer").actions().getFirst().outputs())
                .extracting(OutputDefinition::key)
                .containsExactly("scheduledAt", "firedAt");
    }

    @Test
    void everyConditionOutputsItsResult() {
        assertThat(catalog.condition("area.contains").orElseThrow().outputs())
                .containsExactly(CatalogDefinitionRegistry.CONDITION_RESULT);
    }

    @Test
    void aDisabledOrMissingServiceHidesItsCapabilities() {
        CatalogService area = new CatalogService("area");
        area.setDisabledAt(Instant.now());

        CatalogResponse response = catalog.response(List.of(area, new CatalogService("timer")));

        assertThat(response.services()).extracting(ServiceDefinition::key).containsExactly("timer");
        assertThat(response.conditions()).isEmpty();
        assertThat(catalog.reaction("area.notify"))
                .as("lookups ignore the enabled state")
                .isPresent();
    }

    @Test
    void aServiceRequiresOauthWhenItsConnectorDeclaresIt() {
        assertThat(catalog.requiresOauth("google")).isTrue();
        assertThat(catalog.requiresOauth("deezer")).isFalse();
        assertThat(catalog.requiresOauth("timer")).isFalse();
        assertThat(catalog.requiresOauth("unknown")).isFalse();
    }

    @Test
    void findsEachCapabilityOnlyAsItsKind() {
        assertThat(catalog.action("area.manual")).isPresent();
        assertThat(catalog.action("area.notify")).isEmpty();
        assertThat(catalog.reaction("area.notify")).isPresent();
        assertThat(catalog.reaction("timer.every")).isEmpty();
        assertThat(catalog.condition("area.contains")).isPresent();
        assertThat(catalog.condition("area.manual")).isEmpty();
    }

    @Test
    void rejectsATypeKeyWithoutService() {
        assertThatThrownBy(() -> Catalogs.of(with(reaction("notify"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("notify")
                .hasMessageContaining("service.capability");
    }

    @Test
    void rejectsAnUnknownService() {
        assertThatThrownBy(() -> Catalogs.of(with(reaction("slack.send"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unknown service slack");
    }

    @Test
    void rejectsATypeKeyDeclaredTwice() {
        assertThatThrownBy(() -> Catalogs.of(with(reaction("area.notify"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("area.notify is declared twice");
    }

    @Test
    void rejectsADefinitionWithAnotherKey() {
        ReactionRunner mismatched = new TestReaction("area.other") {
            @Override
            public CapabilityDefinition definition() {
                return definitionOf("area.something_else");
            }
        };

        assertThatThrownBy(() -> Catalogs.of(with(mismatched)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("has another key");
    }

    @Test
    void rejectsAServiceDeclaredTwice() {
        assertThatThrownBy(() -> Catalogs.of(with(service("area"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate key area");
    }

    @Test
    void acceptsMoreDotsAfterTheService() {
        CatalogDefinitionRegistry extended = Catalogs.of(with(reaction("area.slow.idempotent")));

        assertThat(extended.reaction("area.slow.idempotent")).isPresent();
    }

    @Test
    void acceptsATriggerOrConditionOfAnyService() {
        CatalogDefinitionRegistry extended =
                Catalogs.of(with(trigger("google.mail_received"), condition("timer.after")));

        assertThat(extended.action("google.mail_received")).isPresent();
        assertThat(extended.condition("timer.after")).isPresent();
    }

    private static ServiceDefinition service(CatalogResponse response, String key) {
        return response.services().stream()
                .filter(service -> service.key().equals(key))
                .findFirst()
                .orElseThrow();
    }

    private static List<Object> with(Object... extra) {
        List<Object> beans = new ArrayList<>(Catalogs.productionBeans());
        beans.addAll(List.of(extra));
        return beans;
    }

    private static CapabilityDefinition definitionOf(String typeKey) {
        return new CapabilityDefinition(typeKey, typeKey, "Test capability.", List.of(), List.of());
    }

    private static ReactionRunner reaction(String typeKey) {
        return new TestReaction(typeKey);
    }

    private static TriggerCapability trigger(String typeKey) {
        return new TriggerCapability() {
            @Override
            public String typeKey() {
                return typeKey;
            }

            @Override
            public CapabilityDefinition definition() {
                return definitionOf(typeKey);
            }
        };
    }

    private static ConditionRunner condition(String typeKey) {
        return new ConditionRunner() {
            @Override
            public String typeKey() {
                return typeKey;
            }

            @Override
            public CapabilityDefinition definition() {
                return definitionOf(typeKey);
            }

            @Override
            public boolean evaluate(StepContext context) {
                return true;
            }
        };
    }

    private static ConnectorService service(String key) {
        return new ConnectorService() {
            @Override
            public String key() {
                return key;
            }

            @Override
            public String name() {
                return key;
            }

            @Override
            public String description() {
                return "Test service.";
            }
        };
    }

    private static class TestReaction implements ReactionRunner {

        private final String typeKey;

        TestReaction(String typeKey) {
            this.typeKey = typeKey;
        }

        @Override
        public String typeKey() {
            return typeKey;
        }

        @Override
        public CapabilityDefinition definition() {
            return definitionOf(typeKey);
        }

        @Override
        public Map<String, Object> run(StepContext context) {
            return Map.of();
        }
    }
}
