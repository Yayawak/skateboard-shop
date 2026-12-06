package com.skateshop;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** ADR-006: module boundaries are enforced, not just documented. Also writes module diagrams to target/. */
class ModularityTest {

    private final ApplicationModules modules = ApplicationModules.of(SkateShopApplication.class);

    @Test
    @DisplayName("Module boundaries: no cycles, only public APIs / named interfaces cross modules")
    void verifiesModularStructure() {
        modules.verify();
    }

    @Test
    void writesDocumentation() {
        new Documenter(modules).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
