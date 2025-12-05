package com.ia_assistant.os_core;

import com.ia_assistant.os_core.concurrency.Mutex;
import com.ia_assistant.os_core.concurrency.MutexManager;
import com.ia_assistant.os_core.concurrency.Thread;
import com.ia_assistant.os_core.health.SystemHealthMonitor;
import com.ia_assistant.os_core.memory.MemoryManager;
import com.ia_assistant.os_core.scheduler.Scheduler;
import com.ia_assistant.os_core.user.UserManager;
import java.util.Optional;

/**
 * El Kernel (Núcleo) es el cerebro central y el componente fundamental de AuraOS.
 */
public final class Kernel {

    private static Kernel instance;

    private final ProcessManager processManager;
    private final MemoryManager memoryManager;
    private final FileSystemManager fileSystemManager;
    private final UserManager userManager;
    private final MutexManager mutexManager;
    private final Scheduler scheduler;
    private final SystemHealthMonitor healthMonitor; // El Sistema Leukocyte

    private boolean isRunning = false;

    private Kernel() {
        System.out.println("Kernel: Inicializando subsistemas...");
        this.memoryManager = new MemoryManager(128);
        this.processManager = new ProcessManager(this.memoryManager);
        this.fileSystemManager = new FileSystemManager();
        this.userManager = new UserManager();
        this.mutexManager = new MutexManager();
        this.scheduler = this.processManager.getScheduler();
        this.healthMonitor = new SystemHealthMonitor(this); // Inicializamos el monitor
        System.out.println("Kernel: Todos los subsistemas están listos.");
    }

    public static synchronized Kernel getInstance() {
        if (instance == null) {
            instance = new Kernel();
        }
        return instance;
    }

    public void boot() {
        System.out.println("AuraOS iniciando proceso de arranque...");
        this.isRunning = true;
        System.out.println("Kernel: Sistema arrancado. Se requiere autenticación para continuar.");
    }

    public void shutdown() {
        System.out.println("AuraOS iniciando secuencia de apagado...");
        this.userManager.logout();
        this.processManager.terminateAllProcesses();
        this.isRunning = false;
        System.out.println("Kernel: Sistema apagado. ¡Hasta pronto!");
    }

    // --- Lógica de Sincronización (Mutex) ---

    public void lockMutex(Thread thread, int mutexId) {
        Optional<Mutex> mutexOpt = mutexManager.getMutex(mutexId);
        if (!mutexOpt.isPresent()) {
            System.out.printf("Kernel: Thread %d intentó bloquear un mutex inexistente (ID %d).\n", thread.getThreadId(), mutexId);
            return;
        }

        Mutex mutex = mutexOpt.get();
        if (!mutex.lock(thread)) {
            System.out.printf("Kernel: Mutex %d está ocupado. Bloqueando Thread %d (PID %d).\n", 
                mutexId, thread.getThreadId(), thread.getParentProcess().getPid());
            scheduler.blockThread(thread);
        }
    }

    public void unlockMutex(Thread thread, int mutexId) {
        Optional<Mutex> mutexOpt = mutexManager.getMutex(mutexId);
        if (!mutexOpt.isPresent()) {
            System.out.printf("Kernel: Thread %d intentó desbloquear un mutex inexistente (ID %d).\n", thread.getThreadId(), mutexId);
            return;
        }

        Mutex mutex = mutexOpt.get();
        Thread threadToUnblock = mutex.unlock(thread);

        if (threadToUnblock != null) {
            System.out.printf("Kernel: Mutex %d liberado. Desbloqueando al siguiente en la cola: Thread %d.\n", 
                mutexId, threadToUnblock.getThreadId());
            scheduler.unblockThread(threadToUnblock); 
        }
    }

    // Getters para acceder a los gestores de subsistemas
    public ProcessManager getProcessManager() { return processManager; }
    public MemoryManager getMemoryManager() { return memoryManager; }
    public FileSystemManager getFileSystemManager() { return fileSystemManager; }
    public UserManager getUserManager() { return userManager; }
    public MutexManager getMutexManager() { return mutexManager; }
    public Scheduler getScheduler() { return scheduler; }
    public SystemHealthMonitor getHealthMonitor() { return healthMonitor; } // Getter para el monitor

    public boolean isRunning() {
        return isRunning;
    }
}
