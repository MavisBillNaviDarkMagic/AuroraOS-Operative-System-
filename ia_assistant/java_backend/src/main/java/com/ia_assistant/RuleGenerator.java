package com.ia_assistant;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseProblemException;
import com.ia_assistant.RuleGenerator.Rule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RuleGenerator {

    public static class Rule {
        public final String errorPattern;
        public final String suggestionTitle;
        public final String codeFix;

        public Rule(String errorPattern, String suggestionTitle, String codeFix) {
            this.errorPattern = errorPattern;
            this.suggestionTitle = suggestionTitle;
            this.codeFix = codeFix;
        }
        
        @Override
        public String toString() {
            return String.format("Rule{errorPattern='%s', suggestionTitle='%s', codeFix='%s'}",
                    errorPattern.substring(0, Math.min(errorPattern.length(), 40)) + "...",
                    suggestionTitle, codeFix);
        }
    }

    /**
     * Genera una regla a partir de dos strings de código.
     */
    public Optional<Rule> generateRule(String incorrectCode, String correctCode) {
        JavaParser javaParser = new JavaParser();
        String errorMessage;

        try {
            javaParser.parse(incorrectCode);
            return Optional.empty();
        } catch (ParseProblemException e) {
            errorMessage = e.getProblems().get(0).getMessage();
        }

        // Lógica de generación de reglas (la misma que antes)
        if (errorMessage.contains("expected one of \";\"")) {
             if (correctCode.trim().equals(incorrectCode.trim() + ";")) {
                return Optional.of(new Rule(errorMessage, "Añadir punto y coma", ";"));
            }
        }

        Pattern keywordPattern = Pattern.compile("Parse error. Found \"(.*)\", expected one of.*");
        Matcher keywordMatcher = keywordPattern.matcher(errorMessage);
        if (keywordMatcher.find()) {
            String incorrectKeyword = keywordMatcher.group(1);
            if (correctCode.contains("class") && !incorrectCode.contains("class")) { // Simplificación
                 return Optional.of(new Rule(errorMessage, "Corregir palabra clave (p.ej. 'class')", "class"));
            }
        }

        if (errorMessage.contains("reached end of file while parsing")) {
            if (correctCode.trim().endsWith("}") && !incorrectCode.trim().endsWith("}")) {
                 return Optional.of(new Rule(errorMessage, "Añadir llave de cierre '}'", "}"));
            }
        }

        return Optional.empty();
    }

    /**
     * Genera una regla a partir de un par de archivos (método de conveniencia).
     */
    public Optional<Rule> generateRule(Path incorrectFile, Path correctFile) throws IOException {
        String incorrectCode = new String(Files.readAllBytes(incorrectFile));
        String correctCode = new String(Files.readAllBytes(correctFile));
        return generateRule(incorrectCode, correctCode);
    }
    
    // El método main sigue igual para demostraciones anteriores
    public static void main(String[] args) throws IOException {
        System.out.println("--- Iniciando Generador de Reglas Múltiples ---");
        RuleGenerator generator = new RuleGenerator();
        Path baseDir = Paths.get("ia_assistant/java_backend/src/main/resources/repository_samples");
        List<Rule> generatedRules = new ArrayList<>();

        generator.generateRule(baseDir.resolve("MissingSemicolon.java"), baseDir.resolve("MissingSemicolon_fixed.java")).ifPresent(generatedRules::add);
        generator.generateRule(baseDir.resolve("MisspelledKeyword.java"), baseDir.resolve("MisspelledKeyword_fixed.java")).ifPresent(generatedRules::add);

        System.out.println("\n--- ¡Proceso de Aprendizaje Completado! ---");
        if (generatedRules.isEmpty()) {
            System.out.println("No se generaron nuevas reglas.");
        } else {
            System.out.printf("Se generaron %d nuevas reglas:%n", generatedRules.size());
            for (int i = 0; i < generatedRules.size(); i++) {
                System.out.printf("  %d: %s%n", i + 1, generatedRules.get(i));
            }
        }
        System.out.println("-------------------------------------------");
    }
}
