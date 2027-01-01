package momentum.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Copies the data folder into one zip file. The original files are only read, never changed.
 * The zip is written under a temporary name, read back and compared with the originals, and
 * only then given its final name, so a file called momentum-backup-... is always complete.
 */
final class DataBackup {

    static final String FOLDER = "backups";

    private DataBackup() {
    }

    /**
     * @param dataDir the data folder
     * @param target  the zip file to create
     * @param skip    name of a file in the data folder that must not be copied
     * @return how many files the backup holds
     */
    static int create(Path dataDir, Path target, String skip) throws IOException {
        List<Path> files = filesToCopy(dataDir, skip);
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), "backup.", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temp); ZipOutputStream zip = new ZipOutputStream(out)) {
                for (Path file : files) {
                    zip.putNextEntry(new ZipEntry(entryName(dataDir, file)));
                    Files.copy(file, zip);
                    zip.closeEntry();
                }
            }
            verify(temp, dataDir, files);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        return files.size();
    }

    /** Every file of the data folder except earlier backups, temporary files and {@code skip}. */
    private static List<Path> filesToCopy(Path dataDir, String skip) throws IOException {
        List<Path> files = new ArrayList<>();
        Path backups = dataDir.resolve(FOLDER);
        try (Stream<Path> all = Files.walk(dataDir)) {
            for (Path file : (Iterable<Path>) all::iterator) {
                String name = file.getFileName().toString();
                if (Files.isRegularFile(file) && !file.startsWith(backups) && !name.endsWith(".tmp")
                        && !name.equals(skip)) {
                    files.add(file);
                }
            }
        }
        return files;
    }

    /** Reads the zip back and compares the checksum of every file with the original. */
    private static void verify(Path zipFile, Path dataDir, List<Path> files) throws IOException {
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            for (Path file : files) {
                ZipEntry entry = zip.getEntry(entryName(dataDir, file));
                if (entry == null || entry.getCrc() != checksum(file)) {
                    throw new IOException("the copy of " + file.getFileName() + " does not match the original");
                }
            }
        }
    }

    private static long checksum(Path file) throws IOException {
        CRC32 crc = new CRC32();
        try (InputStream in = Files.newInputStream(file)) {
            crc.update(in.readAllBytes());
        }
        return crc.getValue();
    }

    private static String entryName(Path dataDir, Path file) {
        return dataDir.relativize(file).toString().replace('\\', '/');
    }
}
