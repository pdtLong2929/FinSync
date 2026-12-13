package com.finsync.finance.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FileSystemReceiptStorage {

    private final Path root;

    public FileSystemReceiptStorage(@Value("${app.attachments.storage-path}") String storagePath) {
        this.root = Path.of(storagePath).toAbsolutePath().normalize();
    }

    public void write(String storageKey, byte[] content) throws IOException {
        Path destination = resolve(storageKey);
        var privateDirectory = PosixFilePermissions.asFileAttribute(
            PosixFilePermissions.fromString("rwx------"));
        Files.createDirectories(root, privateDirectory);
        Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("rwx------"));
        Files.createDirectories(destination.getParent(), privateDirectory);
        Files.setPosixFilePermissions(destination.getParent(), PosixFilePermissions.fromString("rwx------"));
        Files.createFile(destination, PosixFilePermissions.asFileAttribute(
            PosixFilePermissions.fromString("rw-------")));
        Files.write(destination, content, StandardOpenOption.WRITE);
    }

    public byte[] read(String storageKey) throws IOException {
        Path source = resolve(storageKey);
        if (Files.isSymbolicLink(source) || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Receipt file is not available.");
        }
        return Files.readAllBytes(source);
    }

    public void delete(String storageKey) throws IOException {
        Files.deleteIfExists(resolve(storageKey));
    }

    private Path resolve(String storageKey) {
        Path resolved = root.resolve(storageKey).normalize();
        if (!resolved.startsWith(root) || resolved.equals(root)) {
            throw new IllegalArgumentException("Invalid receipt storage key.");
        }
        return resolved;
    }
}
