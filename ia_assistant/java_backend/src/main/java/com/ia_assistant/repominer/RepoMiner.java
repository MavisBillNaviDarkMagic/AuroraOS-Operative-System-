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

public class RepoMiner {

    private static final List<String> BUG_FIX_KEYWORDS = Arrays.asList(
        "fix", "bug", "patch", "repair", "error", "defect", "issue", "correction", "hotfix"
    );

    public static void main(String[] args) {
        Map<String, String> argsMap = parseArgs(args);
        String repoListFile = "repos.txt";

        try {
            List<String> repoUrls = Files.readAllLines(Paths.get(repoListFile));
            for (String repoUrl : repoUrls) {
                if (repoUrl.trim().isEmpty()) continue;
                System.out.println("\n--- Starting analysis for: " + repoUrl + " ---");
                analyzeRepository(repoUrl, argsMap.get("--since"), argsMap.get("--until"));
            }
        } catch (IOException e) {
            System.err.println("Error reading repository list file: " + repoListFile);
            e.printStackTrace();
        }
    }

    private static void analyzeRepository(String remoteUrl, String sinceDate, String untilDate) {
        String repoName = remoteUrl.substring(remoteUrl.lastIndexOf('/') + 1).replaceAll("\\.git$", "");
        File localPath = new File(repoName + "_repo");
        String outputFileName = repoName + "_bug_fixes.json";
        List<Map<String, Object>> bugFixes = new ArrayList<>();
        Gson gson = new GsonBuilder().setPrettyPrinting().create();

        try {
            Repository repository;
            if (localPath.exists()) {
                System.out.println("Repository already exists. Opening...");
                repository = new FileRepositoryBuilder().setGitDir(new File(localPath, ".git")).build();
            } else {
                System.out.println("Cloning repository from " + remoteUrl + "...");
                Git git = Git.cloneRepository().setURI(remoteUrl).setDirectory(localPath).call();
                repository = git.getRepository();
                System.out.println("Clone complete.");
            }

            try (Git git = new Git(repository)) {
                System.out.println("Analyzing commits...");
                LogCommand log = git.log().all();

                // Date filtering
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
                    String commitMessage = commit.getFullMessage().toLowerCase();
                    if (isBugFixCommit(commitMessage)) {
                        if (commit.getParentCount() == 0) continue;

                        PersonIdent authorIdent = commit.getAuthorIdent();
                        Map<String, String> author = new HashMap<>();
                        author.put("name", authorIdent.getName());
                        author.put("email", authorIdent.getEmailAddress());

                        try (DiffFormatter diffFormatter = new DiffFormatter(DisabledOutputStream.INSTANCE)) {
                            diffFormatter.setRepository(repository);
                            for (RevCommit parent : commit.getParents()) {
                                for (DiffEntry entry : diffFormatter.scan(parent.getTree(), commit.getTree())) {
                                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                                    diffFormatter.setOutputStream(out);
                                    diffFormatter.format(entry);
                                    String diff = out.toString();

                                    Map<String, Object> bugFix = new HashMap<>();
                                    bugFix.put("commit", commit.getName());
                                    bugFix.put("author", author);
                                    bugFix.put("message", commit.getFullMessage());
                                    bugFix.put("diff", diff);
                                    bugFixes.add(bugFix);
                                }
                            }
                        }
                    }
                }
            }

            System.out.println("Saving analysis to " + outputFileName + "...");
            try (FileWriter writer = new FileWriter(outputFileName)) {
                gson.toJson(bugFixes, writer);
            }
            System.out.println("Analysis complete for " + repoName + ". " + bugFixes.size() + " bug fixes found.");

        } catch (IOException | GitAPIException e) {
            System.err.println("An error occurred during analysis of " + repoName);
            e.printStackTrace();
        }
    }

    private static boolean isBugFixCommit(String message) {
        for (String keyword : BUG_FIX_KEYWORDS) {
            if (message.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
    
    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (i + 1 < args.length) {
                map.put(args[i], args[i+1]);
            }
        }
        return map;
    }
}
