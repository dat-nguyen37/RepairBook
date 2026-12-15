package com.repairbook;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(
        packages = "com.repairbook",
        importOptions = ImportOption.DoNotIncludeTests.class
)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainShouldNotDependOnSpringWebOrApi = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework.web..",
                    "..api.."
            )
            .allowEmptyShould(true)
            .because("Tầng domain không được phụ thuộc vào Spring Web hoặc tầng api (docs/03)");

    @ArchTest
    static final ArchRule applicationShouldNotDependOnApi = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAPackage("..api..")
            .allowEmptyShould(true)
            .because("Phụ thuộc chỉ đi một chiều từ api -> application -> domain (docs/03)");

    @ArchTest
    static final ArchRule apiShouldNotAccessInfrastructureDirectly = noClasses()
            .that().resideInAPackage("..api..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
            .allowEmptyShould(true)
            .because("Controller không được gọi repository/infrastructure trực tiếp (docs/03)");

    @ArchTest
    static final ArchRule onlyOneGlobalExceptionHandlerInCommonError = classes()
            .that().areAnnotatedWith(RestControllerAdvice.class)
            .should().resideInAPackage("com.repairbook.common.error..")
            .because("Chỉ có @RestControllerAdvice duy nhất đặt tại common/error (docs/03)");

    @ArchTest
    static final ArchRule modulesShouldNotAccessAnotherModulesInfrastructure = classes()
            .that().resideInAPackage("com.repairbook..")
            .should(notDependOnForeignModuleInfrastructure())
            .because("Module A không được truy cập infrastructure/repository của module B (docs/03)");

    private static ArchCondition<JavaClass> notDependOnForeignModuleInfrastructure() {
        return new ArchCondition<>("not depend on another module's infrastructure package") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String originModule = extractModule(origin.getPackageName());
                if (originModule == null) {
                    return;
                }
                origin.getDirectDependenciesFromSelf().forEach(dep -> {
                    String targetPkg = dep.getTargetClass().getPackageName();
                    if (!targetPkg.startsWith("com.repairbook.")) {
                        return;
                    }
                    String targetModule = extractModule(targetPkg);
                    boolean isTargetInfra = targetPkg.equals("com.repairbook." + targetModule + ".infrastructure")
                            || targetPkg.startsWith("com.repairbook." + targetModule + ".infrastructure.");
                    if (isTargetInfra && targetModule != null && !targetModule.equals(originModule)) {
                        String message = String.format(
                                "Class %s (module '%s') phụ thuộc trái phép vào infrastructure của module '%s' (%s)",
                                origin.getName(), originModule, targetModule, dep.getTargetClass().getName()
                        );
                        events.add(SimpleConditionEvent.violated(origin, message));
                    }
                });
            }

            private String extractModule(String packageName) {
                if (!packageName.startsWith("com.repairbook.")) {
                    return null;
                }
                String rest = packageName.substring("com.repairbook.".length());
                int dot = rest.indexOf('.');
                return dot < 0 ? rest : rest.substring(0, dot);
            }
        };
    }
}
