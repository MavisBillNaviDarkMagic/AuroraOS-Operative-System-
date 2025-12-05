package com.ia_assistant;

import com.ia_assistant.RuleGenerator.Rule;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SuggestionEngine {

    private final List<Rule> rules;

    public SuggestionEngine(List<Rule> rules) {
        this.rules = rules;
    }

    public Suggestion suggestFix(CodeAnalyzer.AnalysisResult analysisResult) {
        if (analysisResult.getStatus().equals("error")) {
            String errorMessage = analysisResult.getMessage();
            for (Rule rule : rules) {
                if (errorMessage.equals(rule.errorPattern)) {
                    String description = String.format("Basado en un error similar, la corrección podría ser: '%s'", rule.codeFix);
                    return new Suggestion(rule.suggestionTitle, description, rule.codeFix);
                }
            }
        }
        return new Suggestion("Sin sugerencia", "No se encontró una sugerencia automática.", null);
    }

    public static class Suggestion {
        public final String title;
        public final String description;
        public final String codeFix;

        public Suggestion(String title, String description, String codeFix) {
            this.title = title;
            this.description = description;
            this.codeFix = codeFix;
        }

        @Override
        public String toString() {
            return String.format("Suggestion{title='%s', description='%s', codeFix='%s'}", title, description, codeFix);
        }
    }

    public static void main(String[] args) throws IOException {
        System.out.println("--- Iniciando Sistema de IA Procedural con Múltiples Reglas ---");

        // 1. Aprender TODAS las reglas del repositorio
        RuleGenerator ruleGenerator = new RuleGenerator();
        Path baseDir = Paths.get("ia_assistant/java_backend/src/main/resources/repository_samples");
        List<Rule> learnedRules = new ArrayList<>();
        ruleGenerator.generateRule(baseDir.resolve("MissingSemicolon.java"), baseDir.resolve("MissingSemicolon_fixed.java")).ifPresent(learnedRules::add);
        ruleGenerator.generateRule(baseDir.resolve("MisspelledKeyword.java"), baseDir.resolve("MisspelledKeyword_fixed.java")).ifPresent(learnedRules::add);

        System.out.printf("Paso 1: Se aprendieron %d reglas del repositorio.%n", learnedRules.size());

        // 2. Iniciar el motor con el nuevo conocimiento
        SuggestionEngine enhancedEngine = new SuggestionEngine(learnedRules);
        System.out.println("Paso 2: Motor 'Enhanced' inicializado con el nuevo conjunto de reglas.");

        // 3. Probar el motor con diferentes errores
        CodeAnalyzer analyzer = new CodeAnalyzer();

        System.out.println("\n--- Prueba 1: Error de Punto y Coma ---");
        String semicolonError = "class Test1 { void method() { System.out.println(1) } }";
        CodeAnalyzer.AnalysisResult res1 = analyzer.checkSyntax(semicolonError);
        Suggestion sug1 = enhancedEngine.suggestFix(res1);
        System.out.println("Análisis: " + res1.getMessage());
        System.out.println("Sugerencia: " + sug1);

        System.out.println("\n--- Prueba 2: Error de Palabra Clave ---");
        String keywordError = "clas Test2 { }";
        CodeAnalyzer.AnalysisResult res2 = analyzer.checkSyntax(keywordError);
        Suggestion sug2 = enhancedEngine.suggestFix(res2);
        System.out.println("Análisis: " + res2.getMessage());
        System.out.println("Sugerencia: " + sug2);
        System.out.println("-----------------------------------------");
    }
}
