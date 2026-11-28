package database;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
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
            Properties properties = buildHibernateProperties(config);
            entityManagerFactory = buildHibernateFactory(config, properties);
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

    private static Properties buildHibernateProperties(DatabaseConfig config) {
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

    private static Object buildHibernateFactory(DatabaseConfig config,
            Properties properties) throws Exception {
        Class<?> configurationClass = Class.forName("org.hibernate.cfg.Configuration");
        Object configuration = configurationClass.getDeclaredConstructor().newInstance();

        configurationClass.getMethod("setProperties", Properties.class)
                .invoke(configuration, properties);

        for (Class<?> entityClass : findEntities(config.get("entity.package"))) {
            configurationClass.getMethod("addAnnotatedClass", Class.class)
                    .invoke(configuration, entityClass);
        }

        return configurationClass.getMethod("buildSessionFactory")
                .invoke(configuration);
    }

    private static List<Class<?>> findEntities(String packageName)
            throws Exception {
        if (packageName == null || packageName.isBlank()) {
            throw new IllegalArgumentException(
                    "La propriete entity.package est obligatoire");
        }

        List<Class<?>> entities = new ArrayList<>();
        String path = packageName.replace('.', '/');
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        java.util.Enumeration<URL> resources = loader.getResources(path);

        while (resources.hasMoreElements()) {
            URL resource = resources.nextElement();
            if (!"file".equals(resource.getProtocol())) {
                continue;
            }

            File directory = new File(resource.toURI());
            File[] files = directory.listFiles();
            if (files == null) {
                continue;
            }

            for (File file : files) {
                if (!file.getName().endsWith(".class")
                        || file.getName().contains("$")) {
                    continue;
                }

                String className = packageName + "."
                        + file.getName().substring(0, file.getName().length() - 6);
                Class<?> type = Class.forName(className);
                if (hasEntityAnnotation(type)) {
                    entities.add(type);
                }
            }
        }

        return entities;
    }

    private static boolean hasEntityAnnotation(Class<?> type) {
        return java.util.Arrays.stream(type.getAnnotations())
                .anyMatch(annotation -> annotation.annotationType().getName()
                        .equals("jakarta.persistence.Entity"));
    }

    private static void copyIfPresent(DatabaseConfig config,
            Properties properties, String source, String target) {
        String value = config.get(source);
        if (value != null) {
            properties.setProperty(target, value);
        }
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
