package ua.fitness.storage;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import ua.fitness.json.JsonMappers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;


public class FileStorage<T> {
    private final Class<T> type;
    private final ObjectMapper jsonMapper = JsonMappers.json();
    private final ObjectMapper yamlMapper = JsonMappers.yaml();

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
}