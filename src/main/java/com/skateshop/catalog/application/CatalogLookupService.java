package com.skateshop.catalog.application;

import com.skateshop.catalog.infra.ProductSearchRepository;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Variant facts for other modules (cart, ordering). Always reads fresh from the database. */
@Service
@Transactional(readOnly = true)
public class CatalogLookupService {

    private final ProductSearchRepository search;

    public CatalogLookupService(ProductSearchRepository search) {
        this.search = search;
    }

    public Map<Long, VariantSnapshot> snapshots(Collection<Long> variantIds) {
        return search.variantSnapshots(variantIds).stream()
                .collect(Collectors.toMap(VariantSnapshot::variantId, Function.identity()));
    }
}
