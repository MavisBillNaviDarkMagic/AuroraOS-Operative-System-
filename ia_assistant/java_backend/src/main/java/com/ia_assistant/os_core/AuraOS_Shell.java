git push -u origin main
package com.ia_assistant.os_core;

import com.ia_assistant.os_core.concurrency.Mutex;
import com.ia_assistant.os_core.concurrency.Thread;
import com.ia_assistant.os_core.health.Anomaly;
import com.ia_assistant.os_core.health.SystemHealthMonitor;
import com.ia_assistant.os_core.memory.MemoryManager;
import com.ia_assistant.os_core.memory.replacement.FIFOStrategy;
import com.ia_assistant.os_core.memory.replacement.LRUStrategy;
import com.ia_assistant.os_core.user.User;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * El Shell (Intérprete de Comandos) es la principal interfaz de usuario para AuraOS.
 */
public class AuraOS_Shell {

    private final Kernel kernel;
    private final Scanner scanner;

    public AuraOS_Shell() {
        this.kernel = Kernel.getInstance();
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        kernel.boot();
        while (kernel.isRunning()) {
            if (!kernel.getUserManager().getCurrentUser().isPresent()) {
                handleLogin();
                if (!kernel.getUserManager().getCurrentUser().isPresent()) continue;
            }
            displayPrompt();
            String command = scanner.nextLine();
            if (command.equalsIgnoreCase("logout")) {
                kernel.getUserManager().logout();
                System.out.println("Sesión cerrada.");
                continue;
            }
            executeCommand(command);
        }
        scanner.close();
        System.out.println("Shell terminado por apagado del sistema.");
    }

    private void handleLogin() {
        System.out.print("AuraOS login: ");
        String username = scanner.nextLine();
        System.out.print("Password: ");
        String password = scanner.nextLine();
        kernel.getUserManager().login(username, password);
    }

    private void displayPrompt() {
        String currentUser = kernel.getUserManager().getCurrentUser().map(User::getUsername).orElse("unknown");
        String prompt = String.format("[%s@auraos]$ ", currentUser);
        System.out.print(prompt);
    }

    private void executeCommand(String input) {
        String[] parts = input.trim().split("\\s+");
        String command = parts[0].toLowerCase();
        String[] args = new String[parts.length - 1];
        System.arraycopy(parts, 1, args, 0, parts.length - 1);

        switch (command) {
            // Kernel, Sesión & Diagnóstico
            case "shutdown": kernel.shutdown(); break;
            case "help": printHelp(); break;
            case "whoami": kernel.getUserManager().getCurrentUser().ifPresent(u -> System.out.println(u.getUsername())); break;
            case "diag": handleDiag(); break; // Nuevo comando de diagnóstico
            
            // Procesos y Scheduler
            case "ps": kernel.getProcessManager().listAllProcesses(); break;
            case "run":
                if (args.length > 0) handleRun(args[0]);
                else System.out.println("Uso: run <ciclos>");
                break;
            case "create-proc":
                if (args.length == 3) handleCreateProcess(args);
                else System.out.println("Uso: create-proc <nombre> <rafaga_cpu> <memoria_MB>");
                break;
            case "kill":
                if (args.length == 1) handleKillProcess(args[0]);
                else System.out.println("Uso: kill <pid>");
                break;

            // Memoria
            case "mem": kernel.getMemoryManager().showMemoryStatus(); break;
            case "mem-access":
                if (args.length == 2) handleMemoryAccess(args);
                else System.out.println("Uso: mem-access <pid> <direccion_virtual_bytes>");
                break;
            case "setmemalgo":
                if(args.length == 1) handleSetMemoryAlgorithm(args[0]);
                else System.out.println("Uso: setmemalgo <fifo|lru>");
                break;

            // Usuarios
            case "useradd":
                if (isRoot()) {
                    if (args.length == 2) kernel.getUserManager().createUser(args[0], args[1]);
                    else System.out.println("Uso: useradd <username> <password>");
                } else System.out.println("Error: Permiso denegado.");
                break;

            // Sincronización
            case "mutex_create": handleMutexCreate(); break;
            case "mutex_list": handleMutexList(); break;
            case "mutex_lock":
                if (args.length == 3) handleMutexLock(args);
                else System.out.println("Uso: mutex_lock <pid> <tid> <mutex_id>");
                break;
            case "mutex_unlock":
                if (args.length == 3) handleMutexUnlock(args);
                else System.out.println("Uso: mutex_unlock <pid> <tid> <mutex_id>");
                break;

            case "": break; // Ignorar líneas vacías
            default: System.out.println("Comando no reconocido: '" + command + "'. Escribe 'help'.");
        }
    }
    
    // --- Handlers de Comandos ---

    private void handleDiag() {
        System.out.println("Iniciando diagnóstico del sistema...");
        SystemHealthMonitor monitor = kernel.getHealthMonitor();
        List<Anomaly> anomalies = monitor.runDiagnostics();
        if (anomalies.isEmpty()) {
            System.out.println("Diagnóstico completado. El sistema parece estar en buen estado.");
        } else {
            System.out.println("Diagnóstico completado. Se han detectado las siguientes anomalías:");
            for (Anomaly anomaly : anomalies) {
                System.out.println("  - " + anomaly);
            }
        }
    }

    private void handleRun(String arg) {
        try {
            kernel.getProcessManager().runSchedulerCycles(Integer.parseInt(arg));
        } catch (NumberFormatException e) {
            System.out.println("Error: El número de ciclos debe ser un entero.");
        }
    }

    private void handleCreateProcess(String[] args) {
        try {
            kernel.getProcessManager().createProcess(args[0], Integer.parseInt(args[1]), Integer.parseInt(args[2]));
        } catch (NumberFormatException e) {
            System.out.println("Error: La ráfaga de CPU y la memoria deben ser números enteros.");
        }
    }

    private void handleKillProcess(String arg) {
        try {
            kernel.getProcessManager().terminateProcess(Integer.parseInt(arg));
        } catch (NumberFormatException e) {
            System.out.println("Error: El PID debe ser un número entero.");
        }
    }

    private void handleMemoryAccess(String[] args) {
        try {
            int pid = Integer.parseInt(args[0]);
            int address = Integer.parseInt(args[1]);
            Process p = kernel.getProcessManager().findProcessById(pid).orElse(null);
            if (p != null) {
                kernel.getMemoryManager().accessMemory(p, address);
            } else {
                System.out.println("Error: No se encontró un proceso activo con PID " + pid);
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: PID y dirección virtual deben ser números enteros.");
        }
    }
    
    private void handleSetMemoryAlgorithm(String algo) {
        if ("fifo".equalsIgnoreCase(algo)) kernel.getMemoryManager().setReplacementStrategy(new FIFOStrategy());
        else if ("lru".equalsIgnoreCase(algo)) kernel.getMemoryManager().setReplacementStrategy(new LRUStrategy());
        else System.out.println("Error: Algoritmo no reconocido. Use 'fifo' o 'lru'.");
    }

    private void handleMutexCreate() {
        kernel.getMutexManager().createMutex();
    }

    private void handleMutexList() {
        System.out.println("--- Estado de Todos los Mutexes ---");
        Map<Integer, Mutex> mutexes = kernel.getMutexManager().getAllMutexes();
        if (mutexes.isEmpty()) {
            System.out.println("(No hay mutexes en el sistema)");
        } else {
            mutexes.values().stream().sorted((m1, m2) -> Integer.compare(m1.getMutexId(), m2.getMutexId())).forEach(m -> {
                String ownerInfo = m.getOwner() != null ?
                    String.format("TID-%d (PID-%d)", m.getOwner().getThreadId(), m.getOwner().getParentProcess().getPid()) : "Ninguno";
                String waitingInfo = m.getWaitingQueue().stream()
                    .map(t -> String.format("TID-%d", t.getThreadId()))
                    .collect(Collectors.joining(", "));
                
                System.out.printf("Mutex ID: %d | Bloqueado: %s | Dueño: %s%n", m.getMutexId(), m.isLocked() ? "Sí" : "No", ownerInfo);
                System.out.printf("  └─ Cola de Espera: [%s]%n", waitingInfo.isEmpty() ? "vacía" : waitingInfo);
            });
        }
        System.out.println("------------------------------------");
    }

    private void handleMutexLock(String[] args) {
        try {
            int pid = Integer.parseInt(args[0]);
            int tid = Integer.parseInt(args[1]);
            int mutexId = Integer.parseInt(args[2]);

            Optional<Thread> threadOpt = kernel.getProcessManager().findThreadInProcess(pid, tid);
            if (threadOpt.isPresent()) {
                kernel.lockMutex(threadOpt.get(), mutexId);
            } else {
                System.out.printf("Error: No se encontró el hilo %d en el proceso %d.%n", tid, pid);
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: PID, TID y Mutex ID deben ser números enteros.");
        }
    }

    private void handleMutexUnlock(String[] args) {
        try {
            int pid = Integer.parseInt(args[0]);
            int tid = Integer.parseInt(args[1]);
            int mutexId = Integer.parseInt(args[2]);

            Optional<Thread> threadOpt = kernel.getProcessManager().findThreadInProcess(pid, tid);
            if (threadOpt.isPresent()) {
                kernel.unlockMutex(threadOpt.get(), mutexId);
            } else {
                System.out.printf("Error: No se encontró el hilo %d en el proceso %d.%n", tid, pid);
            }
        } catch (NumberFormatException e) {
            System.out.println("Error: PID, TID y Mutex ID deben ser números enteros.");
        }
    }

    private boolean isRoot() {
        return kernel.getUserManager().getCurrentUser().map(u -> u.getUsername().equals("root")).orElse(false);
    }

    private void printHelp() {
        System.out.println("--- Comandos de AuraOS (Fase 8: Autodiagnóstico) ---");
        System.out.println("Kernel y Diagnóstico: shutdown, logout, help, whoami, diag");
        System.out.println("Gestión de Usuarios: useradd <user> <pass>");
        System.out.println("Gestión de Procesos: ps, create-proc <n> <t> <m>, run <ciclos>, kill <pid>");
        System.out.println("Gestión de Memoria: mem, mem-access <pid> <dir>, setmemalgo <fifo|lru>");
        System.out.println("Sincronización de Hilos: mutex_create, mutex_list, mutex_lock <pid> <tid> <mid>, mutex_unlock <pid> <tid> <mid>");
        System.out.println("-------------------------------------------------------");
    }

    public static void main(String[] args) {
        new AuraOS_Shell().start();
    }
}
