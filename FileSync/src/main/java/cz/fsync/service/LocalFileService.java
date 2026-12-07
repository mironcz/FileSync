package cz.fsync.service;

import cz.fsync.model.LocalFileEntry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public final class LocalFileService {
    public List<LocalFileEntry> listDirectory(Path directory) throws IOException {
        List<Path> paths;
        try (Stream<Path> entries = Files.list(directory)) {
            paths = entries.toList();
        }
        List<LocalFileEntry> fileEntries = new ArrayList<>(paths.size());
        for (Path path : paths) {
            fileEntries.add(readEntry(path));
        }
        fileEntries.sort(Comparator
                .comparing((LocalFileEntry entry) -> !entry.directory())
                .thenComparing(LocalFileEntry::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(fileEntries);
    }

    private LocalFileEntry readEntry(Path path) throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
        Path fileName = path.getFileName();
        return new LocalFileEntry(
                path,
                fileName == null ? path.toString() : fileName.toString(),
                attributes.isDirectory(),
                attributes.isDirectory() ? 0 : attributes.size(),
                attributes.lastModifiedTime().toInstant());
    }
}
