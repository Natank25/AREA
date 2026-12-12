package io.github.natank25.backend.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogServiceRepository extends JpaRepository<CatalogService, String> {

    List<CatalogService> findAllByDisabledAtIsNullOrderByKeyAsc();

    List<CatalogService> findAllByOrderByKeyAsc();
}
