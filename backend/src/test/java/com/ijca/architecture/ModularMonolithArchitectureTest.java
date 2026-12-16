package com.ijca.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RestController;

/**
 * Kiểm thử kiến trúc Modular Monolith (SRS Chương 15, NFR-MAINT-001, TC-143).
 *
 * Bảo vệ ranh giới cho toàn bộ 8 module nghiệp vụ:
 * identity, career, documents, opportunities, practice, assistant, notifications, operations.
 */
class ModularMonolithArchitectureTest {

    private static final String BASE_PACKAGE = "com.ijca";
    private static final List<String> ALL_MODULES = List.of(
            "identity",
            "career",
            "documents",
            "opportunities",
            "practice",
            "assistant",
            "notifications",
            "operations"
    );

    private static JavaClasses mainClasses;

    @BeforeAll
    static void importMainClasses() {
        mainClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE_PACKAGE);
    }

    @Test
    void modulesShouldBeFreeOfCyclicDependencies() {
        slices()
                .matching(BASE_PACKAGE + ".modules.(*)..")
                .should()
                .beFreeOfCycles()
                .allowEmptyShould(true)
                .check(mainClasses);
    }

    @Test
    void modulesShouldNotAccessInternalPackagesOrRepositoriesOfOtherModules() {
        for (String targetModule : ALL_MODULES) {
            String targetInternalsPrefix = BASE_PACKAGE + ".modules." + targetModule;
            String[] forbiddenPackages = {
                    targetInternalsPrefix + ".infrastructure..",
                    targetInternalsPrefix + ".application..",
                    targetInternalsPrefix + ".domain.."
            };

            for (String callerModule : ALL_MODULES) {
                if (callerModule.equals(targetModule)) {
                    continue;
                }
                noClasses()
                        .that()
                        .resideInAPackage(BASE_PACKAGE + ".modules." + callerModule + "..")
                        .should()
                        .dependOnClassesThat()
                        .resideInAnyPackage(forbiddenPackages)
                        .as(String.format(
                                "Module '%s' chỉ được giao tiếp với module '%s' qua package '.api' công khai, không truy cập domain/application/infrastructure nội bộ.",
                                callerModule, targetModule))
                        .allowEmptyShould(true)
                        .check(mainClasses);
            }
        }
    }

    @Test
    void sharedPackageShouldNotAccessModuleInternalInfrastructureOrApplication() {
        noClasses()
                .that()
                .resideInAPackage(BASE_PACKAGE + ".shared..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        BASE_PACKAGE + ".modules.*.infrastructure..",
                        BASE_PACKAGE + ".modules.*.application.."
                )
                .as("Tầng shared chỉ được gọi module nghiệp vụ thông qua package '.api' công khai.")
                .allowEmptyShould(true)
                .check(mainClasses);
    }

    @Test
    void controllersShouldNotAccessRepositoriesDirectly() {
        noClasses()
                .that()
                .areAnnotatedWith(RestController.class)
                .or()
                .areAnnotatedWith(Controller.class)
                .should()
                .dependOnClassesThat()
                .areAssignableTo(Repository.class)
                .orShould()
                .dependOnClassesThat()
                .resideInAPackage(BASE_PACKAGE + ".modules.*.infrastructure..")
                .as("Controller không được truy cập trực tiếp Repository hoặc tầng infrastructure.")
                .allowEmptyShould(true)
                .check(mainClasses);
    }

    @Test
    void domainLayerShouldNotDependOnApiApplicationOrInfrastructure() {
        noClasses()
                .that()
                .resideInAPackage(BASE_PACKAGE + ".modules.*.domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        BASE_PACKAGE + ".modules.*.api..",
                        BASE_PACKAGE + ".modules.*.application..",
                        BASE_PACKAGE + ".modules.*.infrastructure.."
                )
                .as("Tầng domain phải độc lập, không phụ thuộc api, application hay infrastructure.")
                .allowEmptyShould(true)
                .check(mainClasses);
    }

    @Test
    void infrastructureLayerShouldNotDependOnApiOrApplication() {
        noClasses()
                .that()
                .resideInAPackage(BASE_PACKAGE + ".modules.*.infrastructure..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        BASE_PACKAGE + ".modules.*.api..",
                        BASE_PACKAGE + ".modules.*.application.."
                )
                .as("Tầng infrastructure không được phụ thuộc ngược lên api hoặc application.")
                .allowEmptyShould(true)
                .check(mainClasses);
    }

    @Test
    void repositoriesShouldResideOnlyInModuleInfrastructurePackages() {
        classes()
                .that()
                .areAssignableTo(Repository.class)
                .should()
                .resideInAPackage(BASE_PACKAGE + ".modules.*.infrastructure..")
                .as("Mọi Spring Data Repository phải nằm trong package infrastructure của đúng module sở hữu.")
                .allowEmptyShould(true)
                .check(mainClasses);
    }
}
