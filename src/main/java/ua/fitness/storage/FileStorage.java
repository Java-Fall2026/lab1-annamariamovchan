package ua.fitness.storage;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Reads and writes lists of T as JSON or YAML; the format is chosen by file extension. */
public class FileStorage<T> {
    private final Class<T> type;
    private final ObjectMapper jsonMapper = createMapper(new ObjectMapper());
    private final ObjectMapper yamlMapper = createMapper(new ObjectMapper(new YAMLFactory()));

    public FileStorage(Class<T> type) {
        if (type == null) {
            throw new IllegalArgumentException("type must not be null");
        }
        this.type = type;
    }

    public List<T> load(Path file) throws IOException {
        ObjectMapper mapper = mapperFor(DataFormat.fromPath(file));
        JavaType listType = mapper.getTypeFactory().constructCollectionType(List.class, type);
        try (var reader = Files.newBufferedReader(file)) {
            return mapper.readValue(reader, listType);
        }
    }

    public void save(Path file, List<T> items) throws IOException {
        if (items == null) {
            throw new IllegalArgumentException("items must not be null");
        }
        ObjectMapper mapper = mapperFor(DataFormat.fromPath(file));
        try (var writer = Files.newBufferedWriter(file)) {
            mapper.writeValue(writer, items);
        }
    }

    private ObjectMapper mapperFor(DataFormat format) {
        return format == DataFormat.JSON ? jsonMapper : yamlMapper;
    }

    private static ObjectMapper createMapper(ObjectMapper mapper) {
        mapper.registerModule(new JavaTimeModule());
        // Dates as ISO strings (2026-11-02), not as arrays of numbers
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE);
        return mapper;
    }
}