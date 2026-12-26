package com.epam.gym.config;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;

@Configuration
@EnableTransactionManagement
@PropertySource("${gym.config:classpath:application.properties}")
@ComponentScan({"com.epam.gym.repository", "com.epam.gym.service", "com.epam.gym.facade", "com.epam.gym.metrics"})
public class AppConfig {

    @Bean
    public static PropertySourcesPlaceholderConfigurer propertyPlaceholders() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean(destroyMethod = "close")
    DataSource dataSource(@Value("${gym.db.url}") String url,
                          @Value("${gym.db.username:sa}") String username,
                          @Value("${gym.db.password:}") String password) {
        var dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(url.replace("{uuid}", UUID.randomUUID().toString()));
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        return dataSource;
    }

    @Bean
    DataSourceInitializer databaseInitializer(DataSource dataSource) {
        var initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        initializer.setDatabasePopulator(connection -> {
            rejectLegacySchema(connection);
            new ResourceDatabasePopulator(new ClassPathResource("db/V1__gym_schema.sql")).populate(connection);
        });
        return initializer;
    }

    private static void rejectLegacySchema(Connection connection) throws SQLException {
        for (String table : new String[] {"TRAINEE", "TRAINER"}) {
            try (var columns = connection.getMetaData().getColumns(
                    null, connection.getSchema(), table, "USER_ID")) {
                if (columns.next()) {
                    throw new SQLException("Legacy gym schema detected; back up the database and run "
                            + "db/migrate_to_joined_inheritance.sql before starting the application");
                }
            }
        }
    }

    @Bean
    @DependsOn("databaseInitializer")
    LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
        DatabaseLogging.restrictJdbcDiagnostics();
        var factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setPackagesToScan("com.epam.gym.entity");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of(
                "hibernate.hbm2ddl.auto", "validate",
                "hibernate.jdbc.batch_size", 25,
                "hibernate.order_inserts", true,
                "hibernate.order_updates", true));
        return factory;
    }

    @Bean
    JpaTransactionManager transactionManager(EntityManagerFactory factory) {
        return new JpaTransactionManager(factory);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
}
