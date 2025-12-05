package com.ia_assistant.os_core;

import java.util.HashMap;
import java.util.Map;

/**
 * Gestiona la memoria RAM del sistema operativo simulado.
 * Es responsable de asignar y liberar bloques de memoria para los procesos.
 */
public class MemoryManager {

    private final int totalMemory;
    private int usedMemory;
    private final Map<Integer, Integer> allocationMap; // PID -> Memoria asignada

    /**
     * @param totalMemory La cantidad total de memoria (en MB) que el SO gestionará.
     */
    public MemoryManager(int totalMemory) {
        this.totalMemory = totalMemory;
        this.usedMemory = 0;
        this.allocationMap = new HashMap<>();
        System.out.println("MemoryManager: Listo para gestionar " + totalMemory + "MB de RAM.");
    }

    /**
     * Intenta asignar un bloque de memoria para un proceso.
     * @param pid El ID del proceso que solicita la memoria.
     * @param amount La cantidad de memoria (en MB) solicitada.
     * @return true si la asignación fue exitosa, false si no hay memoria suficiente.
     */
    public synchronized boolean allocate(int pid, int amount) {
        System.out.print("MemoryManager: Proceso " + pid + " solicita " + amount + "MB... ");
        if (usedMemory + amount > totalMemory) {
            System.out.println("Denegado. Memoria insuficiente.");
            return false;
        } else {
            usedMemory += amount;
            allocationMap.put(pid, amount);
            System.out.println("Aprobado. Uso actual: " + usedMemory + "/" + totalMemory + "MB.");
            return true;
        }
    }

    /**
     * Libera la memoria que fue asignada a un proceso.
     * @param pid El ID del proceso cuya memoria se va a liberar.
     */
    public synchronized void free(int pid) {
        if (allocationMap.containsKey(pid)) {
            int amountToFree = allocationMap.remove(pid);
            usedMemory -= amountToFree;
            System.out.println("MemoryManager: Proceso " + pid + " libera " + amountToFree + "MB. Uso actual: " + usedMemory + "/" + totalMemory + "MB.");
        } else {
            // No es un error, el proceso podría no haber alocado memoria.
            System.out.println("MemoryManager: Proceso " + pid + " no tenía memoria asignada para liberar.");
        }
    }

    /**
     * Libera toda la memoria. Se usa durante el apagado del sistema.
     */
    public void clearAllMemory() {
        System.out.println("MemoryManager: Liberando toda la memoria asignada...");
        allocationMap.clear();
        usedMemory = 0;
        System.out.println("MemoryManager: Toda la memoria ha sido liberada.");
    }

    /**
     * Muestra el estado actual de la memoria del sistema.
     */
    public void showMemoryStatus() {
        System.out.println("--- Estado de la Memoria ---");
        System.out.println("Total: " + totalMemory + "MB");
        System.out.println("Usada: " + usedMemory + "MB");
        System.out.println("Disponible: " + (totalMemory - usedMemory) + "MB");
        System.out.println("--- Asignaciones Actuales ---");
        if (allocationMap.isEmpty()) {
            System.out.println("No hay procesos con memoria asignada.");
        } else {
            allocationMap.forEach((pid, mem) -> 
                System.out.println("PID: " + pid + "\tMemoria: " + mem + "MB")
            );
        }
        System.out.println("---------------------------");
    }
}
