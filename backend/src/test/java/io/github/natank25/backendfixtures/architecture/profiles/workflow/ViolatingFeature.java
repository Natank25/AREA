package io.github.natank25.backendfixtures.architecture.profiles.workflow;

import io.github.natank25.backendfixtures.architecture.profiles.api.ApiFixture;
import io.github.natank25.backendfixtures.architecture.profiles.worker.WorkerFixture;

/** Test-only violation: a feature type depending on both runtime packages. */
public record ViolatingFeature(ApiFixture api, WorkerFixture worker) {}
