package com.company.difytokenquery.config;

import com.company.difytokenquery.db.DatasourceConfig;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ConfigService {
    public static final String DEFAULT_DATASOURCE_ID = "company-170-dify-pg";
    public static final String DEFAULT_DATASOURCE_NAME = "公司170dify pg库";
    public static final String DEFAULT_DIFY_FRONTEND_URL = "http://192.2.2.170:8180";
    public static final String APP_DIR_NAME = "DifyTokenQueryTool";

    private final Path configFile;
    private final ObjectMapper objectMapper;

    public ConfigService() {
        this(defaultConfigFile());
    }

    public ConfigService(Path configFile) {
        this.configFile = configFile;
        this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    public AppConfig load() throws IOException {
        if (!Files.exists(configFile) || Files.size(configFile) == 0) {
            AppConfig defaultConfig = createDefaultConfig();
            save(defaultConfig);
            return defaultConfig;
        }

        AppConfig config = objectMapper.readValue(configFile.toFile(), AppConfig.class);
        normalize(config);
        save(config);
        return config;
    }

    public void save(AppConfig config) throws IOException {
        normalize(config);
        Path parent = configFile.getParent();
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }
        objectMapper.writeValue(configFile.toFile(), config);
    }

    public String exportConfigJson(AppConfig config, boolean maskPasswords) throws IOException {
        AppConfig snapshot = new AppConfig();
        snapshot.setDefaultDatasourceId(config.getDefaultDatasourceId());
        snapshot.setTheme(normalizeTheme(config.getTheme()));
        List<DatasourceConfig> exported = new ArrayList<DatasourceConfig>();
        if (config.getDatasources() != null) {
            for (DatasourceConfig item : config.getDatasources()) {
                DatasourceConfig copy = item.copy();
                copy.normalize();
                if (maskPasswords) {
                    copy.setPassword("");
                    copy.setDifyPassword("");
                }
                exported.add(copy);
            }
        }
        snapshot.setDatasources(exported);
        return objectMapper.writeValueAsString(snapshot);
    }

    public int importConfigJson(String json, AppConfig targetConfig, boolean overwriteExisting) throws IOException {
        if (json == null || json.trim().isEmpty()) {
            throw new IOException("导入内容为空");
        }
        AppConfig incoming = objectMapper.readValue(json, AppConfig.class);
        if (incoming == null || incoming.getDatasources() == null || incoming.getDatasources().isEmpty()) {
            throw new IOException("导入文件中未包含有效的 Dify 环境配置");
        }
        if (targetConfig.getDatasources() == null) {
            targetConfig.setDatasources(new ArrayList<DatasourceConfig>());
        }
        Map<String, DatasourceConfig> existingById = new LinkedHashMap<String, DatasourceConfig>();
        for (DatasourceConfig item : targetConfig.getDatasources()) {
            item.normalize();
            existingById.put(item.getId(), item);
        }

        int importedCount = 0;
        for (DatasourceConfig item : incoming.getDatasources()) {
            if (item == null) {
                continue;
            }
            DatasourceConfig copy = item.copy();
            copy.normalize();
            DatasourceConfig existing = existingById.get(copy.getId());
            if (existing != null) {
                if (overwriteExisting) {
                    // Preserve local passwords if imported copy has masked/blank passwords.
                    if (isBlank(copy.getPassword()) && !isBlank(existing.getPassword())) {
                        copy.setPassword(existing.getPassword());
                    }
                    if (isBlank(copy.getDifyPassword()) && !isBlank(existing.getDifyPassword())) {
                        copy.setDifyPassword(existing.getDifyPassword());
                    }
                    existing.copyFrom(copy);
                    importedCount++;
                }
            } else {
                targetConfig.getDatasources().add(copy);
                existingById.put(copy.getId(), copy);
                importedCount++;
            }
        }
        normalize(targetConfig);
        return importedCount;
    }

    public void writeExportFile(Path file, AppConfig config, boolean maskPasswords) throws IOException {
        String json = exportConfigJson(config, maskPasswords);
        Files.write(file, json.getBytes(StandardCharsets.UTF_8));
    }

    public String readFileUtf8(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    public Path getConfigFile() {
        return configFile;
    }

    public static Path defaultConfigFile() {
        return resolveConfigFile(
                System.getProperty("os.name", ""),
                System.getProperty("user.home", "."),
                System.getenv("APPDATA"),
                System.getenv("XDG_CONFIG_HOME")
        );
    }

    static Path resolveConfigFile(String osName, String userHome, String appDataEnv, String xdgConfigHomeEnv) {
        String os = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        Path preferred;
        if (os.contains("win")) {
            Path base = !isBlank(appDataEnv)
                    ? Paths.get(appDataEnv)
                    : Paths.get(userHome, "AppData", "Roaming");
            preferred = base.resolve(APP_DIR_NAME).resolve("config.json");
        } else if (os.contains("mac")) {
            preferred = Paths.get(userHome, "Library", "Application Support", APP_DIR_NAME, "config.json");
        } else {
            Path base = !isBlank(xdgConfigHomeEnv)
                    ? Paths.get(xdgConfigHomeEnv)
                    : Paths.get(userHome, ".config");
            preferred = base.resolve(APP_DIR_NAME).resolve("config.json");
        }

        // Keep backward compatibility if a macOS/Linux user already had config in the legacy AppData/Roaming path.
        if (!os.contains("win") && !Files.exists(preferred)) {
            Path legacy = Paths.get(userHome, "AppData", "Roaming", APP_DIR_NAME, "config.json");
            if (Files.exists(legacy)) {
                return legacy;
            }
        }
        return preferred;
    }

    public static AppConfig createDefaultConfig() {
        AppConfig config = new AppConfig();
        DatasourceConfig datasource = new DatasourceConfig();
        datasource.setId(DEFAULT_DATASOURCE_ID);
        datasource.setName(DEFAULT_DATASOURCE_NAME);
        datasource.setHost("192.2.2.170");
        datasource.setPort(5432);
        datasource.setDatabase("dify");
        datasource.setJdbcUrl("jdbc:postgresql://192.2.2.170:5432/dify");
        datasource.setDifyFrontendUrl(DEFAULT_DIFY_FRONTEND_URL);
        datasource.setUsername("postgres");
        datasource.setPassword("difyai123456");
        datasource.setEnabled(true);

        List<DatasourceConfig> datasources = new ArrayList<DatasourceConfig>();
        datasources.add(datasource);
        config.setDatasources(datasources);
        config.setDefaultDatasourceId(DEFAULT_DATASOURCE_ID);
        config.setTheme("light");
        return config;
    }

    private void normalize(AppConfig config) {
        config.setTheme(normalizeTheme(config.getTheme()));
        if (config.getDatasources() == null) {
            config.setDatasources(new ArrayList<DatasourceConfig>());
        }
        if (config.getDatasources().isEmpty()) {
            AppConfig defaultConfig = createDefaultConfig();
            config.setDatasources(defaultConfig.getDatasources());
            config.setDefaultDatasourceId(defaultConfig.getDefaultDatasourceId());
            return;
        }

        String defaultId = config.getDefaultDatasourceId();
        boolean defaultExists = false;
        for (DatasourceConfig datasource : config.getDatasources()) {
            fillBuiltInDifyFrontendUrl(datasource);
            datasource.normalize();
            if (datasource.getId().equals(defaultId)) {
                defaultExists = true;
            }
        }
        if (!defaultExists) {
            config.setDefaultDatasourceId(config.getDatasources().get(0).getId());
        }
    }

    private void fillBuiltInDifyFrontendUrl(DatasourceConfig datasource) {
        if (!DEFAULT_DATASOURCE_ID.equals(datasource.getId())) {
            return;
        }
        if (datasource.getDifyFrontendUrl() == null || datasource.getDifyFrontendUrl().trim().isEmpty()) {
            datasource.setDifyFrontendUrl(DEFAULT_DIFY_FRONTEND_URL);
        }
    }

    private static String normalizeTheme(String theme) {
        return "dark".equalsIgnoreCase(theme) ? "dark" : "light";
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
