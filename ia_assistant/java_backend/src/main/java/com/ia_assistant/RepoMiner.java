package com.ia_assistant;

import com.ia_assistant.RuleGenerator.Rule;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.util.io.DisabledOutputStream;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RepoMiner {

    public static void main(String[] args) throws IOException, GitAPIException {
        System.out.println("--- Iniciando Minero de Repositorios IA ---");

        // 1. Preparar el generador de reglas y la lista para almacenar las reglas aprendidas
        RuleGenerator ruleGenerator = new RuleGenerator();
        List<Rule> learnedRules = new ArrayList<>();

        // 2. Abrir el repositorio de Git
        File repoDir = new File("sample_java_project");
        try (Git git = Git.open(repoDir)) {
            Repository repository = git.getRepository();
            Iterable<RevCommit> commits = git.log().all().call();

            System.out.println("Analizando historial de Git en busca de correcciones...");

            // 3. Iterar sobre los commits para encontrar correcciones
            for (RevCommit commit : commits) {
                if (commit.getFullMessage().toLowerCase().startsWith("fix")) {
                    System.out.printf("\n>> Encontrada corrección en commit: %s%n", commit.getShortMessage());

                    if (commit.getParentCount() == 0) continue;
                    RevCommit parent = commit.getParent(0);

                    // 4. Comparar el commit de la corrección con su padre para encontrar los cambios
                    try (ObjectReader reader = repository.newObjectReader();
                         DiffFormatter diffFormatter = new DiffFormatter(DisabledOutputStream.INSTANCE)) {
                        
                        diffFormatter.setRepository(repository);
                        List<DiffEntry> diffs = diffFormatter.scan(parent.getTree(), commit.getTree());

                        // 5. Para cada archivo modificado, intentar generar una regla
                        for (DiffEntry entry : diffs) {
                            if (entry.getChangeType() == DiffEntry.ChangeType.MODIFY && entry.getNewPath().endsWith(".java")) {
                                System.out.println("   Analizando cambios en: " + entry.getNewPath());
                                String oldContent = getContent(repository, entry.getOldId().toObjectId());
                                String newContent = getContent(repository, entry.getNewId().toObjectId());

                                // 6. Usar el RuleGenerator para crear una regla a partir de los cambios
                                Optional<Rule> newRule = ruleGenerator.generateRule(oldContent, newContent);
                                newRule.ifPresent(rule -> {
                                    learnedRules.add(rule);
                                    System.out.println("   ¡NUEVA REGLA APRENDIDA! -> " + rule);
                                });
                            }
                        }
                    }
                }
            }
        }

        // 7. Resumen final
        System.out.println("\n--- Proceso de Minería Completado ---");
        if (learnedRules.isEmpty()) {
            System.out.println("No se aprendió ninguna regla nueva del repositorio.");
        } else {
            System.out.printf("¡Éxito! Se aprendieron %d nuevas reglas del repositorio.%n", learnedRules.size());
        }
        System.out.println("-------------------------------------");
    }

    private static String getContent(Repository repo, ObjectId objectId) throws IOException {
        try (ObjectReader objectReader = repo.newObjectReader();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            objectReader.open(objectId).copyTo(baos);
            return baos.toString();
        }
    }
}
