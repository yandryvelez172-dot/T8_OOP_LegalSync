package ec.edu.espe.legalsync.utils;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import ec.edu.espe.legalsync.exception.PersistenceException;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Generic UTF-8 JSON file repository powered by Gson.
 * Serializes completely in memory before writing to avoid truncated or
 * corrupted files, and automatically recovers missing/corrupted files to an
 * empty JSON array per SRS R-003.
 *
 * @param <T> domain entity type stored in this JSON file
 * @author CodeLex Team, ESPE
 */
public class JsonRepository<T> implements DataPersistence<T> {

    private static final String EMPTY_JSON_ARRAY = "[]" + System.lineSeparator();

    private final Path filePath;
    private final Type listType;
    private final Gson gson;

    public JsonRepository(Path filePath, Type listType, Gson gson) {
        this.filePath = filePath;
        this.listType = listType;
        this.gson = gson;
    }

    public Path getFilePath() {
        return filePath;
    }

    @Override
    public void initializeStorage() throws PersistenceException {
        try {
            Path parent = filePath.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            if (!Files.exists(filePath) || !isValidJsonArrayFile()) {
                writeRawUtf8(EMPTY_JSON_ARRAY);
            }
        } catch (IOException e) {
            throw new PersistenceException("ERR-JSON-INIT",
                    "No se pudo inicializar el archivo de datos: " + filePath.getFileName(), e);
        }
    }

    @Override
    public List<T> loadAll() throws PersistenceException {
        initializeStorage();
        try {
            String content = Files.readString(filePath, StandardCharsets.UTF_8).trim();
            if (content.isEmpty()) {
                writeRawUtf8(EMPTY_JSON_ARRAY);
                return new ArrayList<>();
            }
            List<T> parsed = gson.fromJson(content, listType);
            return (parsed != null) ? new ArrayList<>(parsed) : new ArrayList<>();
        } catch (JsonParseException e) {
            try {
                writeRawUtf8(EMPTY_JSON_ARRAY);
            } catch (IOException ignored) {
                // Recovery failure is reported via PersistenceException below
            }
            throw new PersistenceException("ERR-JSON-PARSE",
                    "El archivo JSON estaba dañado y fue reinicializado: " + filePath.getFileName(), e);
        } catch (IOException e) {
            throw new PersistenceException("ERR-JSON-READ",
                    "No se pudo leer el archivo de datos: " + filePath.getFileName(), e);
        }
    }

    @Override
    public void saveAll(List<T> items) throws PersistenceException {
        try {
            Path parent = filePath.toAbsolutePath().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            List<T> safeItems = (items != null) ? items : Collections.emptyList();
            String json = gson.toJson(safeItems, listType) + System.lineSeparator();
            writeRawUtf8(json);
        } catch (JsonParseException e) {
            throw new PersistenceException("ERR-JSON-SERIALIZE",
                    "Error al serializar los datos en formato JSON para: " + filePath.getFileName(), e);
        } catch (IOException e) {
            throw new PersistenceException("ERR-JSON-WRITE",
                    "No se pudo guardar el archivo de datos: " + filePath.getFileName(), e);
        }
    }

    private boolean isValidJsonArrayFile() {
        try {
            String content = Files.readString(filePath, StandardCharsets.UTF_8).trim();
            if (content.isEmpty()) {
                return false;
            }
            JsonElement element = JsonParser.parseString(content);
            if (!element.isJsonArray()) {
                return false;
            }
            gson.fromJson(element, listType);
            return true;
        } catch (IOException | JsonParseException | IllegalStateException e) {
            return false;
        }
    }

    private void writeRawUtf8(String content) throws IOException {
        Files.writeString(filePath, content, StandardCharsets.UTF_8);
    }
}
