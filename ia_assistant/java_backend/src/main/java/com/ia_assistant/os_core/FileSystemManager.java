package com.ia_assistant.os_core;

import com.ia_assistant.os_core.user.User;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Gestiona un sistema de archivos simulado, ahora con propiedad y permisos.
 */
public class FileSystemManager {

    private final Node root;
    private final Kernel kernel; // Referencia al Kernel para acceder al UserManager

    // --- Clases de Nodos con Permisos ---

    private abstract static class Node {
        String name;
        User owner;
        int permissions; // 4: read, 2: write. 6 = rw, 4 = r, 0 = --

        Node(String name, User owner, int permissions) {
            this.name = name;
            this.owner = owner;
            this.permissions = permissions;
        }
        abstract boolean isDirectory();
    }

    private static class FileNode extends Node {
        StringBuilder content;
        FileNode(String name, User owner) {
            super(name, owner, 6); // Default: read/write for owner
            this.content = new StringBuilder();
        }
        @Override boolean isDirectory() { return false; }
    }

    private static class DirectoryNode extends Node {
        Map<String, Node> children;
        DirectoryNode(String name, User owner) {
            super(name, owner, 7); // Default: rwx for owner (7 for consistency)
            this.children = new TreeMap<>();
        }
        @Override boolean isDirectory() { return true; }
    }

    // --- Constructor ---

    public FileSystemManager() {
        this.kernel = Kernel.getInstance();
        // El propietario del directorio raíz es el superusuario 'root'
        User rootUser = this.kernel.getUserManager().findUserByName("root").orElseThrow();
        this.root = new DirectoryNode("/", rootUser);
        System.out.println("FileSystemManager: Listo. Propiedad y permisos activados.");
    }

    // --- Lógica de Permisos ---

    private boolean hasPermission(Node node, User user, int requiredPermission) {
        // El usuario root siempre tiene permiso
        if (user.getUsername().equals("root")) {
            return true;
        }
        // El propietario del archivo tiene permiso si el bit está activado
        if (node.owner.getUid() == user.getUid()) {
            return (node.permissions & requiredPermission) == requiredPermission;
        }
        // Otros usuarios no tienen permiso (modelo simple)
        return false;
    }

    private String formatPermissions(int perms) {
        StringBuilder sb = new StringBuilder();
        sb.append((perms & 4) == 4 ? 'r' : '-');
        sb.append((perms & 2) == 2 ? 'w' : '-');
        // Añadimos 'x' para consistencia, aunque no lo usemos
        sb.append((perms & 1) == 1 ? 'x' : '-');
        return sb.toString();
    }

    // --- Comandos del Sistema de Archivos ---

    public void listDirectory(String path) {
        User currentUser = kernel.getUserManager().getCurrentUser().orElse(null);
        if (currentUser == null) return; // No debería ocurrir en un shell logueado

        System.out.println("Contenido de '" + path + "':");
        Node node = findNode(path);
        if (node == null || !node.isDirectory()) {
            System.out.println("Error: La ruta no existe o no es un directorio.");
            return;
        }

        DirectoryNode dir = (DirectoryNode) node;
        if (dir.children.isEmpty()) {
            System.out.println("(directorio vacío)");
        } else {
            System.out.printf("%-10s %-8s %s%n", "Permisos", "Dueño", "Nombre");
             System.out.println("--------------------------------");
            dir.children.forEach((name, child) -> {
                String type = child.isDirectory() ? "/" : "";
                System.out.printf("%-10s %-8s %s%s%n", 
                    formatPermissions(child.permissions), 
                    child.owner.getUsername(), 
                    name, 
                    type);
            });
        }
    }

    public boolean createFile(String path) {
        User currentUser = kernel.getUserManager().getCurrentUser().orElse(null);
        if (currentUser == null) return false;

        int lastSlash = path.lastIndexOf('/');
        if (lastSlash == -1) return false;
        String parentPath = (lastSlash == 0) ? "/" : path.substring(0, lastSlash);
        String fileName = path.substring(lastSlash + 1);

        Node parentNode = findNode(parentPath);
        if (parentNode == null || !parentNode.isDirectory()) {
            System.out.println("Error: El directorio padre no existe.");
            return false;
        }

        if (!hasPermission(parentNode, currentUser, 2)) { // Requiere permiso de escritura en el padre
            System.out.println("Error: Permiso denegado para escribir en '" + parentPath + "'.");
            return false;
        }

        DirectoryNode parentDir = (DirectoryNode) parentNode;
        if (parentDir.children.containsKey(fileName)) {
            System.out.println("Error: Ya existe un archivo o directorio con ese nombre.");
            return false;
        }

        parentDir.children.put(fileName, new FileNode(fileName, currentUser));
        System.out.println("Archivo creado: " + path);
        return true;
    }

    public void writeFile(String path, String content) {
        User currentUser = kernel.getUserManager().getCurrentUser().orElse(null);
        if (currentUser == null) return;

        Node node = findNode(path);
        if (node == null || node.isDirectory()) {
            System.out.println("Error: El archivo no existe o es un directorio.");
            return;
        }
        if (!hasPermission(node, currentUser, 2)) { // Permiso de escritura
            System.out.println("Error: Permiso denegado para escribir en '" + path + "'.");
            return;
        }
        ((FileNode) node).content = new StringBuilder(content);
        System.out.println("Contenido escrito en " + path);
    }

    public void readFile(String path) {
        User currentUser = kernel.getUserManager().getCurrentUser().orElse(null);
        if (currentUser == null) return;

        Node node = findNode(path);
        if (node == null || node.isDirectory()) {
            System.out.println("Error: El archivo no existe o es un directorio.");
            return;
        }
        if (!hasPermission(node, currentUser, 4)) { // Permiso de lectura
            System.out.println("Error: Permiso denegado para leer '" + path + "'.");
            return;
        }
        System.out.println("--- Contenido de " + path + " ---");
        System.out.println(((FileNode) node).content.toString());
        System.out.println("-------------------------");
    }
    
    public void changePermissions(String path, int newPerms) {
        User currentUser = kernel.getUserManager().getCurrentUser().orElse(null);
        if (currentUser == null) return;
        Node node = findNode(path);
        if (node == null) {
            System.out.println("Error: El archivo no existe.");
            return;
        }
        // Solo el dueño o root pueden cambiar permisos
        if (!node.owner.getUsername().equals(currentUser.getUsername()) && !currentUser.getUsername().equals("root")) {
            System.out.println("Error: Permiso denegado. Solo el propietario o root pueden cambiar los permisos.");
            return;
        }
        node.permissions = newPerms;
        System.out.println("Permisos de '" + path + "' cambiados a " + newPerms);
    }

    private Node findNode(String path) {
        if (path.equals("/")) return root;
        String[] parts = path.substring(1).split("/");
        Node current = root;
        for (String part : parts) {
            if (current == null || !current.isDirectory()) return null;
            current = ((DirectoryNode) current).children.get(part);
        }
        return current;
    }
}
