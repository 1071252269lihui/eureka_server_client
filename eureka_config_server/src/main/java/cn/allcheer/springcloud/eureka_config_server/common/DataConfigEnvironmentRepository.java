package cn.allcheer.springcloud.eureka_config_server.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.config.environment.Environment;
import org.springframework.cloud.config.environment.PropertySource;
import org.springframework.cloud.config.server.environment.EnvironmentRepository;
import org.springframework.cloud.config.server.environment.JdbcEnvironmentProperties;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.util.StringUtils;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

/**
 * @author lihui
 */
@Slf4j
public class DataConfigEnvironmentRepository implements EnvironmentRepository {

    private final JdbcTemplate jdbc;

    private String sql;

    private final PropertiesResultSetExtractor extractor = new PropertiesResultSetExtractor();

    public DataConfigEnvironmentRepository(JdbcTemplate jdbcTemplate, JdbcEnvironmentProperties properties) {
        this.jdbc = jdbcTemplate;
        this.sql = properties.getSql();
    }

    @SuppressWarnings("null")
    @Override
    public Environment findOne(String application, String profile, String label) {
        String config = application;
        if (!StringUtils.hasText(profile)) {
            profile = "default";
        }
        if (!profile.startsWith("default")) {
            profile = "default," + profile;
        }
        String[] profiles = StringUtils.commaDelimitedListToStringArray(profile);
        Environment environment = new Environment(application, profiles);
        if (!config.startsWith("application")) {
            config = "application," + config;
        }
        List<String> applications = new ArrayList<String>(new LinkedHashSet<>(
                Arrays.asList(StringUtils.commaDelimitedListToStringArray(config))));
        List<String> envs = new ArrayList<String>(new LinkedHashSet<>(Arrays.asList(profiles)));
        Collections.reverse(applications);
        Collections.reverse(envs);
        for (String app : applications) {
            for (String env : envs) {
                Map<String, String> next = jdbc.query(this.sql, this.extractor,
                        new Object[] { app, env });
                if (!next.isEmpty()) {
                    log.info("从数据库加载配置: application={}, profile={}, label={}，配置项: {}", app, env, label, next);
                    environment.add(new PropertySource(app + "-" + env, next));
                }
            }
        }
        return environment;
    }
}

class PropertiesResultSetExtractor implements ResultSetExtractor<Map<String, String>> {

    @SuppressWarnings("null")
    @Override
    public Map<String, String> extractData(ResultSet rs)
            throws SQLException, DataAccessException {
        Map<String, String> map = new LinkedHashMap<>();
        while (rs.next()) {
            map.put(rs.getString(1), rs.getString(2));
        }
        return map;
    }

}
