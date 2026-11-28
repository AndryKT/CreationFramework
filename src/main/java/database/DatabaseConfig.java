package database;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public class DatabaseConfig {

    private final Properties properties;

    private DatabaseConfig(Properties properties) {
        this.properties = properties;
    }

    public static DatabaseConfig load(String location,
            ClassLoader classLoader) throws IOException {
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Chemin database.config absent");
        }

        Properties properties = new Properties();
        try (InputStream input = open(location, classLoader)) {
            properties.load(input);
        }
        return new DatabaseConfig(properties);
    }

    private static InputStream open(String location,
            ClassLoader classLoader) throws IOException {
        Path path = Paths.get(location);
        if (Files.exists(path)) {
            return new FileInputStream(path.toFile());
        }

        String classpathLocation = location.startsWith("/")
                ? location.substring(1)
                : location;
        InputStream input = classLoader.getResourceAsStream(classpathLocation);
        if (input == null) {
            throw new IOException("Fichier de configuration introuvable : " + location);
        }
        return input;
    }

    public String get(String key) {
        return properties.getProperty(key);
    }

    public Properties asProperties() {
        Properties copy = new Properties();
        copy.putAll(properties);
        return copy;
    }
}
