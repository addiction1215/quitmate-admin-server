package com.quitmate.user.internalAccount.entity;

import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.dialect.MySQLDialect;
import org.hibernate.engine.config.spi.ConfigurationService;
import org.hibernate.tool.schema.spi.DelayedDropRegistryNotAvailableImpl;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.orm.jpa.hibernate.SpringImplicitNamingStrategy;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 운영 관리자 서버는 ddl-auto: update다. 엔티티가 KAN-6 DDL과 다르면 Hibernate가 칸을 더하거나 다른 모양으로 표를 만든다.
 * DB 없이 MySQL 방언으로 Hibernate가 만들 DDL을 뽑아, 운영에 적용한 KAN-6 DDL의 칸·타입·길이·NULL 여부·PK와 맞는지 확인한다.
 *
 * <pre>
 * user_id      bigint       NOT NULL            PRIMARY KEY (user_id), FK fk_internal_account_user → users(id)
 * reason       varchar(20)  NOT NULL            CHECK chk_internal_account_reason IN ('TEAM','REVIEW','TEST')
 * memo         varchar(100) DEFAULT NULL
 * created_date datetime(6)  DEFAULT NULL
 * updated_date datetime(6)  DEFAULT NULL
 * </pre>
 */
class InternalAccountDdlTest {

    private StandardServiceRegistry registry;

    @AfterEach
    void close() {
        if (registry != null) {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @DisplayName("Hibernate가 MySQL에서 만들 internal_account DDL이 KAN-6 DDL과 같다")
    @Test
    void mysqlDdlMatchesKan6(@TempDir Path dir) throws Exception {
        // given
        Path out = dir.resolve("internal_account.sql");
        registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.DIALECT, MySQLDialect.class.getName())
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .applySetting(AvailableSettings.PHYSICAL_NAMING_STRATEGY, CamelCaseToUnderscoresNamingStrategy.class.getName())
                .applySetting(AvailableSettings.IMPLICIT_NAMING_STRATEGY, SpringImplicitNamingStrategy.class.getName())
                .applySetting(AvailableSettings.JAKARTA_HBM2DDL_DATABASE_ACTION, "none")
                .applySetting(AvailableSettings.JAKARTA_HBM2DDL_SCRIPTS_ACTION, "create")
                .applySetting(AvailableSettings.JAKARTA_HBM2DDL_SCRIPTS_CREATE_TARGET, out.toString())
                .build();
        Metadata metadata = new MetadataSources(registry).addAnnotatedClass(InternalAccount.class).buildMetadata();

        // when
        SchemaManagementToolCoordinator.process(metadata, registry,
                registry.requireService(ConfigurationService.class).getSettings(),
                DelayedDropRegistryNotAvailableImpl.INSTANCE);
        String ddl = Files.readString(out).toLowerCase().replaceAll("\\s+", " ");
        System.out.println("[internal_account DDL by Hibernate/MySQL] " + ddl);

        // then
        assertThat(ddl).contains("create table internal_account (");
        assertThat(ddl).contains("user_id bigint not null");
        assertThat(ddl).doesNotContain("auto_increment");
        assertThat(ddl).contains("reason varchar(20) not null");
        assertThat(ddl).containsPattern("memo varchar\\(100\\)[,)]");
        assertThat(ddl).containsPattern("created_date datetime\\(6\\)[,)]");
        assertThat(ddl).containsPattern("updated_date datetime\\(6\\)[,)]");
        assertThat(ddl).contains("primary key (user_id)");
        // MySQL ENUM으로 만들지 않는다. 외래 키는 운영 DDL에 있으니 엔티티는 만들지 않는다
        assertThat(ddl).doesNotContain("enum(");
        assertThat(ddl).doesNotContain("foreign key");
    }
}
