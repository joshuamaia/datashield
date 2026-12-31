package br.com.joshuamaia.datashield;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "br.com.joshuamaia.datashield", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest static final ArchRule domainUsesOnlyJavaAndOtherDomains = classes().that().resideInAPackage("..domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "javax.crypto..", "..domain..");

    @ArchTest static final ArchRule applicationIgnoresInfrastructure = noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest static final ArchRule applicationIgnoresWebAndPersistence = noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "jakarta.servlet..", "org.springframework.web..", "org.springframework.data..", "org.springframework.jdbc..", "tools.jackson..");

    @ArchTest static final ArchRule entitiesStayInPersistence = classes().that().areAnnotatedWith("jakarta.persistence.Entity")
            .should().onlyHaveDependentClassesThat().resideInAPackage("..persistence..");

    @ArchTest static final ArchRule inboundAdaptersDoNotUsePersistence = noClasses().that().resideInAPackage("..adapters.in..")
            .should().dependOnClassesThat().resideInAPackage("..persistence..");

    @ArchTest static final ArchRule modulesHaveNoCycles = slices().matching("br.com.joshuamaia.datashield.(*)..").should().beFreeOfCycles();
}
