package io.github.natank25.backend.testsupport;

import io.github.natank25.backend.catalog.CatalogDefinitionRegistry;
import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.TriggerCapability;
import io.github.natank25.backend.connectors.area.AreaService;
import io.github.natank25.backend.connectors.area.ContainsCondition;
import io.github.natank25.backend.connectors.area.ManualAction;
import io.github.natank25.backend.connectors.area.NotifyReaction;
import io.github.natank25.backend.connectors.area.ai.ClassifyReaction;
import io.github.natank25.backend.connectors.area.ai.SummarizeReaction;
import io.github.natank25.backend.connectors.deezer.DeezerService;
import io.github.natank25.backend.connectors.deezer.PlaySoundReaction;
import io.github.natank25.backend.connectors.google.GoogleService;
import io.github.natank25.backend.connectors.timer.EveryTrigger;
import io.github.natank25.backend.connectors.timer.TimerService;
import java.util.List;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.web.client.RestClient;

/** Catalogs built without a Spring context, for unit tests. */
public final class Catalogs {

    private Catalogs() {}

    /** The connector beans of the application. {@code NotifyReaction} has no service: do not run it. */
    public static List<Object> productionBeans() {
        return List.of(
                new TimerService(),
                new AreaService(),
                new GoogleService(),
                new DeezerService(),
                new EveryTrigger(),
                new ManualAction(),
                new ContainsCondition(),
                new NotifyReaction(null),
                new ClassifyReaction(null),
                new SummarizeReaction(null),
                new PlaySoundReaction(RestClient.builder()));
    }

    /** A catalog built from {@code beans}, as the application builds it from its context. */
    public static CatalogDefinitionRegistry of(List<?> beans) {
        DefaultListableBeanFactory factory = beanFactory(beans);
        return new CatalogDefinitionRegistry(
                factory.getBeanProvider(ConnectorService.class),
                factory.getBeanProvider(TriggerCapability.class),
                factory.getBeanProvider(ReactionRunner.class),
                factory.getBeanProvider(ConditionRunner.class));
    }

    /** A bean factory holding {@code beans} as singletons. */
    public static DefaultListableBeanFactory beanFactory(List<?> beans) {
        DefaultListableBeanFactory factory = new DefaultListableBeanFactory();
        for (int i = 0; i < beans.size(); i++) {
            factory.registerSingleton("bean" + i, beans.get(i));
        }
        return factory;
    }
}
