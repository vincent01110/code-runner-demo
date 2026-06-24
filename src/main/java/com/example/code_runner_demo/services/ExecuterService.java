package com.example.code_runner_demo.services;

import com.example.code_runner_demo.dto.ExecutionResponseDTO;
import com.example.code_runner_demo.dto.ResultDTO;
import com.example.code_runner_demo.dto.SubmissionDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@Service
public class ExecuterService {
    private static final int TIMEOUT_SECONDS = 10;

    private final Semaphore compilerLimiter = new Semaphore(10);

    // FIXED: Directly instantiate to prevent Spring dependency injection startup crashes
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Path sharedWorkspacePath;

    public ExecuterService() {
        // Automatically references the user home directory on both Windows and Mac
        String userHome = System.getProperty("user.home");
        this.sharedWorkspacePath = Path.of(userHome, "contest-workspace");

        try {
            // 1. Ensure local host directory exists
            Files.createDirectories(this.sharedWorkspacePath);

            // 2. AUTOMATION: Tell Spring to check, build, and run the Docker engine itself
            initDockerContainer();
        } catch (Exception e) {
            System.err.println("Fatal: Initialization failed: " + e.getMessage());
        }
    }

    /**
     * Automatically handles the Docker background container lifecycle on startup.
     * Removes the need for you to run manual commands in your terminal.
     */
    private void initDockerContainer() {
        try {
            System.out.println("Checking background Docker engine...");

            // Try to wake up the container if it already exists but is asleep
            Process startProcess = new ProcessBuilder("docker", "start", "java-worker").start();
            int exitCode = startProcess.waitFor();

            // If exitCode is not 0, it means the container doesn't exist yet. Let's create it fresh!
            if (exitCode != 0) {
                System.out.println("Persistent container 'java-worker' not found. Creating it now...");

                Process createProcess = new ProcessBuilder(
                        "docker", "run", "-d",
                        "--name", "java-worker",
                        "--cpus=3",
                        "-v", sharedWorkspacePath.toAbsolutePath().toString() + ":/workspace",
                        "openjdk:27-ea-slim",
                        "sleep", "infinity"
                ).start();

                int createExit = createProcess.waitFor();
                if (createExit == 0) {
                    System.out.println("--> Successfully initialized and started 'java-worker' container!");
                } else {
                    String error = new String(createProcess.getErrorStream().readAllBytes());
                    System.err.println("--> Failed to create container automatically. Docker Error: " + error);
                }
            } else {
                System.out.println("--> Background container 'java-worker' is active and ready.");
            }
        } catch (Exception e) {
            System.err.println("CRITICAL WARNING: Could not communicate with Docker daemon!");
            System.err.println("Make sure Docker Desktop is open and running on your machine! Error: " + e.getMessage());
        }
    }

    public ExecutionResponseDTO getResult(SubmissionDTO submission) {
        String submissionId = "sub-" + UUID.randomUUID().toString().substring(0, 8);
        Path submissionFolder = sharedWorkspacePath.resolve(submissionId);

        try {
            compilerLimiter.acquire();
            Files.createDirectories(submissionFolder);

            return runJavaInsideWorker(submissionFolder, submissionId, submission);
        } catch (Exception e) {
            System.err.println("Error initializing execution: " + e.getMessage());
            return new ExecutionResponseDTO("runtime_error", List.of(), 0, 0, "Execution initialization failed.");
        } finally {
            compilerLimiter.release();
            if (Files.exists(submissionFolder)) {
                deleteDirectory(submissionFolder.toFile());
            }
        }
    }

    private ExecutionResponseDTO runJavaInsideWorker(Path submissionFolder, String submissionId, SubmissionDTO submission) throws Exception {
        String source = buildHarness(submission.getCode(), getTestCases(submission.getProblemId()));
        Path sourceFile = submissionFolder.resolve("Runner.java");
        Files.writeString(sourceFile, source);

        long wallStart = System.currentTimeMillis();
        String innerContainerPath = "/workspace/" + submissionId;

        ProcessBuilder pb = new ProcessBuilder(
                "docker", "exec", "java-worker", "sh", "-c",
                String.format("javac %1$s/Runner.java && java -cp %1$s Runner", innerContainerPath)
        );

        Process process = pb.start();

        String stdout = new String(process.getInputStream().readAllBytes());
        String stderr = new String(process.getErrorStream().readAllBytes());

        boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        long wallMs = System.currentTimeMillis() - wallStart;

        if (!finished) {
            new ProcessBuilder("docker", "exec", "java-worker", "pkill", "-f", submissionId).start();
            process.destroyForcibly();
            return new ExecutionResponseDTO("timeout", List.of(), wallMs, 0, "Execution Timed Out");
        }

        List<ResultDTO> results = List.of();
        String status = "ok";
        long pureCodeRuntimeMs = 0; // Keeps your DTO signature happy

        if (!stdout.isBlank() && stdout.trim().startsWith("[")) {
            try {
                ResultDTO[] array = objectMapper
                        .readerFor(ResultDTO[].class)
                        .without(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .readValue(stdout);
                results = Arrays.asList(array);

                // FIXED: Sum up the individual test case millisecond decimals
                double totalMilliseconds = 0.0;
                for (ResultDTO result : results) {
                    // Ensure your ResultDTO field/getter is updated to match: getRuntimeMs() returning a double
                    totalMilliseconds += result.getRuntimeMs();
                }

                // Math.round ensures 0.8ms becomes 1ms instead of truncating down to 0
                pureCodeRuntimeMs = Math.round(totalMilliseconds);

            } catch (Exception e) {
                System.err.println("!!! JACKSON PARSING CRASHED !!!");
                e.printStackTrace();
                status = "runtime_error";
            }
        } else {
            status = !stderr.isBlank() ? "compile_error" : "runtime_error";
            if (stderr.isBlank()) {
                stderr = stdout;
            }
        }

        if (process.exitValue() != 0 && results.isEmpty()) {
            status = "runtime_error";
        }

        return new ExecutionResponseDTO(status, results, pureCodeRuntimeMs, 0, stderr);
    }

    private String buildHarness(String userCode, List<TestCase> testCases) {
        StringBuilder sb = new StringBuilder();

        sb.append("""
            import java.util.*;

            public class Runner {
            
                private static String formatResult(Object obj) {
                    if (obj == null) return "null";
                    if (obj instanceof int[]) return Arrays.toString((int[]) obj);
                    if (obj instanceof String[]) return Arrays.toString((String[]) obj);
                    if (obj instanceof Object[]) return Arrays.deepToString((Object[]) obj);
                    return String.valueOf(obj);
                }
            
                // ---- USER CODE ----
            """);

        sb.append(userCode);

        sb.append("""

                // ---- END USER CODE ----

                public static void main(String[] args) {
                    List<String> results = new ArrayList<>();
            """);

        for (int i = 0; i < testCases.size(); i++) {
            TestCase tc = testCases.get(i);
            sb.append(String.format("""
                    try {
                        long start = System.nanoTime();
                        Object actual = solve(%s);
                        // FIXED: Divide by 1000000.0 to get exact milliseconds as a decimal
                        double ms = (System.nanoTime() - start) / 1000000.0;
                        
                        String actualStr = formatResult(actual);
                        boolean passed = actualStr.equals("%s");
                        
                        // FIXED: Key changed to 'runtimeMs'
                        String json = "{'testCase':%d,'passed':" + passed + ",'actual':'" + actualStr + "','expected':'%s','runtimeMs':" + ms + ",'error':null}";
                        results.add(json.replace("'", "\\""));
                    } catch (Exception e) {
                        String errMsg = e.getMessage() != null ? e.getMessage().replace("'", "") : "Runtime Exception";
                        String json = "{'testCase':%d,'passed':false,'actual':null,'expected':'%s','runtimeMs':0.0,'error':'" + errMsg + "'}";
                        results.add(json.replace("'", "\\""));
                    }
            """,
                    tc.inputLiteral(),
                    tc.expected(),
                    i + 1,
                    tc.expected(),
                    i + 1,
                    tc.expected()
            ));
        }

        sb.append("""
                    System.out.println("[" + String.join(",", results) + "]");
                }
            }
            """);

        return sb.toString();
    }

    public record TestCase(String inputLiteral, String expected) {
    }

    private List<TestCase> getTestCases(String problemId) {
        return switch (problemId) {
            case "two-sum" -> List.of(
                    new TestCase("new int[]{2,7,11,15}, 9", "[0, 1]"),
                    new TestCase("new int[]{3,2,4}, 6", "[1, 2]")
            );
            case "reverse-string" -> List.of(
                    new TestCase("\"hello\"", "olleh"),
                    new TestCase("\"world\"", "dlrow")
            );
            default -> throw new IllegalArgumentException("Unknown problem: " + problemId);
        };
    }

    private void deleteDirectory(File dir) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                deleteDirectory(f);
            }
        }
        dir.delete();
    }
}