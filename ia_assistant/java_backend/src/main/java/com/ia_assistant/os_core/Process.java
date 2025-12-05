package com.ia_assistant.os_core;

import com.ia_assistant.os_core.concurrency.Thread;
import com.ia_assistant.os_core.memory.PageTable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Representa un Proceso: un contenedor de recursos (memoria, archivos)
 * y el propietario de uno o más hilos de ejecución.
 */
public class Process {

    public static final int PAGE_SIZE_KB = 4;
    private static int nextPid = 1;

    private final int pid;
    private final String name;
    private int burstTime; // Tiempo de ráfaga total para la simulación
    
    // Recursos del proceso
    private final PageTable pageTable;
    private final int virtualSizeInPages;

    // El proceso ahora es dueño de una lista de hilos
    private final List<Thread> threads;

    public Process(String name, int burstTime, int virtualSizeInMB) {
        this.pid = nextPid++;
        this.name = name;
        this.burstTime = Math.max(1, burstTime);
        
        // Inicialización de recursos
        this.pageTable = new PageTable();
        this.virtualSizeInPages = (int) Math.ceil((double) virtualSizeInMB * 1024 / PAGE_SIZE_KB);
        for (int i = 0; i < this.virtualSizeInPages; i++) {
            this.pageTable.provisionPage(i);
        }

        // Usamos una lista segura para concurrencia por si se añaden hilos dinámicamente
        this.threads = new CopyOnWriteArrayList<>();
        
        // Al crear un proceso, automáticamente se crea su hilo principal.
        System.out.println("Proceso Creado: " + this.toString());
        this.createThread(); // Crea el primer hilo
    }

    /**
     * Crea un nuevo hilo de ejecución dentro de este proceso.
     * @return El hilo recién creado.
     */
    public Thread createThread() {
        Thread newThread = new Thread(this);
        this.threads.add(newThread);
        return newThread;
    }

    public void terminate() {
        System.out.printf("Proceso %d ('%s'): Terminando todos sus hilos.\n", this.pid, this.name);
        for (Thread t : threads) {
            t.setState(Thread.ThreadState.TERMINATED);
        }
        threads.clear();
    }
    
    public boolean hasActiveThreads() {
        return threads.stream().anyMatch(t -> t.getState() != Thread.ThreadState.TERMINATED);
    }

    // --- Getters ---
    public int getPid() { return pid; }
    public String getName() { return name; }
    public int getBurstTime() { return burstTime; }
    public PageTable getPageTable() { return pageTable; }
    public int getVirtualSizeInPages() { return virtualSizeInPages; }
    public List<Thread> getThreads() { 
        return Collections.unmodifiableList(threads); 
    }

    @Override
    public String toString() {
        return String.format("Proceso[PID=%d, Nombre='%s', Hilos=%d, TamañoVirtual=%d páginas (%d KB)]", 
            pid, name, threads.size(), virtualSizeInPages, virtualSizeInPages * PAGE_SIZE_KB);
    }
}
