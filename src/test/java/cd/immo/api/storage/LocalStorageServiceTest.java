package cd.immo.api.storage;

import cd.immo.api.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LocalStorageServiceTest {

    @TempDir
    Path root;

    private LocalStorageService service() {
        return new LocalStorageService(
                new AppProperties(null, null, new AppProperties.Upload(root.toString()), null, null, null));
    }

    @Test
    void savesReadsAndDeletes() {
        LocalStorageService storage = service();

        storage.save("properties/1/a.jpg", new byte[]{1, 2});

        assertThat(storage.read("properties/1/a.jpg")).hasValueSatisfying(b -> assertThat(b).containsExactly(1, 2));
        assertThat(storage.url("properties/1/a.jpg")).isEqualTo("/files/properties/1/a.jpg");
        storage.deleteQuietly("properties/1/a.jpg");
        assertThat(storage.read("properties/1/a.jpg")).isEmpty();
    }

    @Test
    void refusesKeysOutsideTheRoot() throws Exception {
        Path outside = Files.writeString(root.getParent().resolve("secret-" + System.nanoTime() + ".txt"), "x");
        LocalStorageService storage = service();

        storage.deleteQuietly("../" + outside.getFileName());

        assertThat(outside).exists();
        assertThat(storage.read("../" + outside.getFileName())).isEmpty();
        Files.deleteIfExists(outside);
    }

    @Test
    void keyFromUrl() {
        assertThat(StorageService.keyFromUrl("/files/profiles/u.jpg")).hasValue("profiles/u.jpg");
        assertThat(StorageService.keyFromUrl("https://ailleurs/x.jpg")).isEmpty();
    }
}
