package com.ia_assistant;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.Problem;

import java.util.List;

public class CodeAnalyzer {

    /**
     * Analiza una cadena de código Java en busca de errores de sintaxis.
     *
     * @param codeString El código a analizar.
     * @return Un objeto AnalysisResult que contiene los resultados del análisis.
     */
    public AnalysisResult checkSyntax(String codeString) {
        JavaParser javaParser = new JavaParser();
        ParseResult<CompilationUnit> parseResult = javaParser.parse(codeString);

        if (parseResult.isSuccessful() && parseResult.getResult().isPresent()) {
            return new AnalysisResult("ok", "La sintaxis es válida.", null);
        } else {
            List<Problem> problems = parseResult.getProblems();
            // Devuelve el primer problema encontrado para simplificar
            Problem firstProblem = problems.get(0);
            return new AnalysisResult("error", firstProblem.getMessage(), firstProblem.getVerboseMessage());
        }
    }

    /**
     * Clase interna para representar el resultado del análisis.
     */
    public static class AnalysisResult {
        private final String status;
        private final String message;
        private final String details;

        public AnalysisResult(String status, String message, String details) {
            this.status = status;
            this.message = message;
            this.details = details;
        }

        @Override
        public String toString() {
            return "AnalysisResult{" +
                    "status='" + status + '\'' +
                    ", message='" + message + '\'' +
                    (details != null ? ", details='" + details + '\'' : "") +
                    '}';
        }

        // Getters si son necesarios en el futuro
        public String getStatus() { return status; }
        public String getMessage() { return message; }
        public String getDetails() { return details; }
    }

    // Ejemplo de uso
    public static void main(String[] args) {
        CodeAnalyzer analyzer = new CodeAnalyzer();

        String correctCode = "class MyClass { void myMethod() { System.out.println(\"Hola, mundo!\"); } }";
        AnalysisResult resultCorrect = analyzer.checkSyntax(correctCode);
        System.out.println("Analizando código correcto: " + resultCorrect);

        String incorrectCode = "class MyClass { void myMethod() { System.out.println(\"Hola, mundo!\") }"; // Falta un punto y coma
        AnalysisResult resultIncorrect = analyzer.checkSyntax(incorrectCode);
        System.out.println("Analizando código incorrecto: " + resultIncorrect);
    }
}
