package com.ia_assistant.os_core.concurrency;

import java.util.LinkedList;
import java.util.Queue;

/**
 * Representa un Mutex (Exclusión Mutua), un mecanismo de sincronización para
 * proteger secciones críticas y prevenir condiciones de carrera.
 */
public class Mutex {

    private final int mutexId;
    private boolean isLocked = false;
    private Thread owner = null;
    private final Queue<Thread> waitingQueue = new LinkedList<>();

    public Mutex(int mutexId) {
        this.mutexId = mutexId;
    }

    public int getMutexId() {
        return mutexId;
    }

    public boolean isLocked() {
        return isLocked;
    }

    public Thread getOwner() {
        return owner;
    }

    public Queue<Thread> getWaitingQueue() {
        return new LinkedList<>(waitingQueue);
    }

    /**
     * El hilo intenta tomar el lock. Si el mutex está libre, se convierte en el propietario.
     * Si está ocupado, el hilo se añade a la cola de espera.
     * La decisión de bloquear el hilo la toma el Kernel/Scheduler, no el Mutex mismo.
     * 
     * @param requester El hilo que solicita el lock.
     * @return true si el lock se adquirió inmediatamente, false si el hilo debe esperar.
     */
    public synchronized boolean lock(Thread requester) {
        if (!isLocked) {
            System.out.printf("Mutex %d: Adquirido por Thread %d.\n", mutexId, requester.getThreadId());
            this.isLocked = true;
            this.owner = requester;
            return true; // Lock adquirido
        } else {
            if (!waitingQueue.contains(requester) && requester != owner) {
                 System.out.printf("Mutex %d: Thread %d no pudo adquirir el lock, añadido a la cola de espera.\n", mutexId, requester.getThreadId());
                waitingQueue.add(requester);
            }
            return false; // Debe esperar
        }
    }

    /**
     * Libera el lock. Si hay hilos esperando, el primero de la cola se convierte
     * en el candidato para ser desbloqueado.
     * 
     * @param requester El hilo que intenta liberar el lock.
     * @return El hilo que estaba esperando y que ahora está listo para ser desbloqueado, o null si no había ninguno.
     */
    public synchronized Thread unlock(Thread requester) {
        if (!isLocked) {
             System.out.printf("Mutex %d: Intento de unlock cuando no estaba bloqueado por Thread %d.\n", mutexId, requester.getThreadId());
            return null;
        }
        if (requester != owner) {
            System.out.printf("Mutex %d: ERROR - Thread %d intentó liberar un lock que no le pertenece (Dueño: Thread %d).\n", 
                mutexId, requester.getThreadId(), owner.getThreadId());
            return null; // No se puede liberar un lock que no es tuyo
        }

        System.out.printf("Mutex %d: Liberado por Thread %d.\n", mutexId, requester.getThreadId());
        this.owner = null;
        this.isLocked = false;

        // Si hay hilos esperando, sacar el primero para que sea desbloqueado por el scheduler.
        Thread threadToUnblock = waitingQueue.poll();
        if (threadToUnblock != null) {
            // El mutex se auto-asigna al siguiente hilo en la cola para evitar que otro se cuele.
            this.isLocked = true;
            this.owner = threadToUnblock;
            System.out.printf("Mutex %d: Otorgado automáticamente a Thread %d que estaba esperando.\n", mutexId, threadToUnblock.getThreadId());
        }
        return threadToUnblock;
    }

    @Override
    public String toString() {
        String ownerStr = (owner != null) ? "Thread " + owner.getThreadId() : "None";
        return String.format("Mutex[ID=%d, Locked=%b, Owner=%s, Waiting=%d]", 
            mutexId, isLocked, ownerStr, waitingQueue.size());
    }
}
