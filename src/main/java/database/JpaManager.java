package database;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Properties;

/** Gestion JPA sans dependance compilee vers Hibernate ou un driver JDBC. */
public final class JpaManager {

    private static Object entityManagerFactory;

    private JpaManager() {
    }

    public static synchronized void initialize(DatabaseConfig config) {
        if (entityManagerFactory != null) {
            return;
        }

        try {
            loadDriver(config.get("db.driver"));
            Properties properties = buildJpaProperties(config);
            String unitName = valueOrDefault(config.get("jpa.persistence-unit"), "ApplicationPU");

            Class<?> persistence = Class.forName("jakarta.persistence.Persistence");
            Method create = persistence.getMethod(
                    "createEntityManagerFactory", String.class, Map.class);
            entityManagerFactory = create.invoke(null, unitName, properties);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Impossible d'initialiser JPA. Ajoutez Jakarta Persistence et un provider JPA dans WEB-INF/lib.", e);
        } catch (Exception e) {
            throw new IllegalStateException("Erreur d'initialisation de la base de donnees", e);
        }
    }

    private static void loadDriver(String driver) throws ClassNotFoundException {
        if (driver != null && !driver.isBlank()) {
            Class.forName(driver);
        }
    }

    private static Properties buildJpaProperties(DatabaseConfig config) {
        Properties properties = new Properties();
        copyIfPresent(config, properties, "db.driver", "jakarta.persistence.jdbc.driver");
        copyIfPresent(config, properties, "db.url", "jakarta.persistence.jdbc.url");
        copyIfPresent(config, properties, "db.username", "jakarta.persistence.jdbc.user");
        copyIfPresent(config, properties, "db.password", "jakarta.persistence.jdbc.password");
        copyIfPresent(config, properties, "jpa.dialect", "hibernate.dialect");
        copyIfPresent(config, properties, "jpa.ddl-auto", "hibernate.hbm2ddl.auto");
        copyIfPresent(config, properties, "jpa.show-sql", "hibernate.show_sql");
        return properties;
    }

    private static void copyIfPresent(DatabaseConfig config,
            Properties properties, String source, String target) {
        String value = config.get(source);
        if (value != null) {
            properties.setProperty(target, value);
        }
    }

    private static String valueOrDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public static Object createEntityManager() {
        if (entityManagerFactory == null) {
            throw new IllegalStateException("JPA n'est pas initialise");
        }
        try {
            return entityManagerFactory.getClass()
                    .getMethod("createEntityManager")
                    .invoke(entityManagerFactory);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Impossible de creer l'EntityManager", e);
        }
    }

    public static void closeEntityManager(Object entityManager) {
        invokeIfPresent(entityManager, "close");
    }

    public static synchronized void close() {
        invokeIfPresent(entityManagerFactory, "close");
        entityManagerFactory = null;
    }

    private static void invokeIfPresent(Object target, String methodName) {
        if (target == null) {
            return;
        }
        try {
            target.getClass().getMethod(methodName).invoke(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Impossible d'appeler " + methodName, e);
        }
    }
}
