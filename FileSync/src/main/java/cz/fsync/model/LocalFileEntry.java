package cz.fsync.model;

import java.nio.file.Path;
import java.time.Instant;

public record LocalFileEntry(
        Path path,
        String name,
        boolean directory,
        long sizeBytes,
        Instant lastModified
) {
}
