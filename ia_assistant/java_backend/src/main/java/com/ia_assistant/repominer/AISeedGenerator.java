package com.ia_assistant.repominer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.LogCommand;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.util.io.DisabledOutputStream;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;

public class AISeedGenerator {

    private static final Map<String, List<String>> CATEGORY_KEYWORDS = new LinkedHashMap<>();
    static {
        CATEGORY_KEYWORDS.put("bugfix", Arrays.asList("fix", "bug", "patch", "repair", "error", "defect", "correction", "hotfix"));
        CATEGORY_KEYWORDS.put("feature", Arrays.asList("feature", "add", "implement", "introduce", "feat"));
        CATEGORY_KEYWORDS.put("refactor", Arrays.asList("refactor", "restructure", "cleanup", "improve", "rework"));
        CATEGORY_KEYWORDS.put("docs", Arrays.asList("docs", "documentation", "readme", "javadoc"));
        CATEGORY_KEYWORDS.put("test", Arrays.asList("test", "testing", "tests"));
        CATEGORY_KEYWORDS.put("chore", Arrays.asList("chore", "build", "release", "deps", "ci"));
    }

    public static void main(String[] args) {
        Map<String, String> argsMap = parseArgs(args);
        String repoListFile = "repos.txt";

        try {
            List<String> repoUrls = Files.readAllLines(Paths.get(repoListFile));
            for (String repoUrl : repoUrls) {
                if (repoUrl.trim().isEmpty()) continue;
                System.out.println("\n--- Generating AI Seeds for: " + repoUrl + " ---");
                generateSeedsForRepository(repoUrl, argsMap.get("--since"), argsMap.get("--until"));
            }
        } catch (IOException e) {
            System.err.println("Error reading repository list file: " + repoListFile);
            e.printStackTrace();
        }
    }

    private static void generateSeedsForRepository(String remoteUrl, String sinceDate, String untilDate) {
        String repoName = remoteUrl.substring(remoteUrl.lastIndexOf('/') + 1).replaceAll("\\.git$", "");
        File localPath = new File(repoName + "_repo");
        String outputFileName = repoName + "_ai_seeds.json";
        List<Map<String, Object>> seeds = new ArrayList<>();
        Gson gson = new GsonBuilder().setPrettyPrinting().create();

        try {
            Repository repository;
            if (!localPath.exists() || !new File(localPath, ".git").exists()) {
                 System.out.println("Cloning repository from " + remoteUrl + "...");
                Git.cloneRepository().setURI(remoteUrl).setDirectory(localPath).call();
                 System.out.println("Clone complete.");
            }
            repository = new FileRepositoryBuilder().setGitDir(new File(localPath, ".git")).build();

            try (Git git = new Git(repository)) {
                System.out.println("Fetching latest changes...");
                git.fetch().setCheckFetchedObjects(true).call();
                System.out.println("Analyzing commits...");
                LogCommand log = git.log().all();

                if (sinceDate != null || untilDate != null) {
                    SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
                    try {
                        if (sinceDate != null) log.setSince(formatter.parse(sinceDate));
                        if (untilDate != null) log.setUntil(formatter.parse(untilDate));
                    } catch (ParseException e) {
                        System.err.println("Error parsing dates. Please use YYYY-MM-DD format.");
                        return;
                    }
                }

                Iterable<RevCommit> commits = log.call();
                for (RevCommit commit : commits) {
                    if (commit.getParentCount() == 0) continue;

                    String category = categorizeCommit(commit.getFullMessage().toLowerCase());
                    PersonIdent authorIdent = commit.getAuthorIdent();
                    Map<String, String> author = new HashMap<>();
                    author.put("name", authorIdent.getName());
                    author.put("email", authorIdent.getEmailAddress());

                    List<String> diffs = new ArrayList<>();
                    try (DiffFormatter diffFormatter = new DiffFormatter(DisabledOutputStream.INSTANCE)) {
                        diffFormatter.setRepository(repository);
                        for (RevCommit parent : commit.getParents()) {
                            for (DiffEntry entry : diffFormatter.scan(parent.getTree(), commit.getTree())) {
                                ByteArrayOutputStream out = new ByteArrayOutputStream();
                                diffFormatter.setOutputStream(out);
                                diffFormatter.format(entry);
                                diffs.add(out.toString());
                            }
                        }
                    }

                    Map<String, Object> seed = new HashMap<>();
                    seed.put("commit_hash", commit.getName());
                    seed.put("author", author);
                    seed.put("category", category);
                    seed.put("message", commit.getFullMessage());
                    seed.put("diffs", diffs);
                    seeds.add(seed);
                }
            }

            System.out.println("Saving AI seeds to " + outputFileName + "...");
            try (FileWriter writer = new FileWriter(outputFileName)) {
                gson.toJson(seeds, writer);
            }
            System.out.println("Seed generation complete for " + repoName + ". " + seeds.size() + " seeds generated.");

        } catch (IOException | GitAPIException e) {
            System.err.println("An error occurred during seed generation for " + repoName);
            e.printStackTrace();
        }
    }

    private static String categorizeCommit(String message) {
        for (Map.Entry<String, List<String>> entry : CATEGORY_KEYWORDS.entrySet()) {
            for (String keyword : entry.getValue()) {
                if (message.contains(keyword)) {
                    return entry.getKey();
                }
            }
        }
        return "other";
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (i + 1 < args.length) {
                map.put(args[i], args[i + 1]);
            }
        }
        return map;
    }
}
