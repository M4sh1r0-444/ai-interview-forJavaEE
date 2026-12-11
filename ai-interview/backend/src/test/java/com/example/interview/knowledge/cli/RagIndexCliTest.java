package com.example.interview.knowledge.cli;

import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 向量 RAG 改造 P1-06：索引命令入口的参数解析与「连错库」护栏。
 * 打包 jar 不含测试配置，请求 classpath 中不存在的 profile 会让数据源静默回落到默认库——
 * 这正是曾经把 stub 构建误打到实际库的路径，此处固定为必须拒绝。
 */
class RagIndexCliTest {

    private static ConfigurableApplicationContext contextWithProfiles(String... profiles) {
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        when(context.getEnvironment()).thenReturn(environment);
        return context;
    }

    @Test
    void profileWithoutConfigOnClasspathIsRejectedBeforeAnyCommandRuns() {
        assertThatThrownBy(() -> RagIndexCli.rejectMissingProfileConfig(contextWithProfiles("ghost-profile")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ghost-profile")
                .hasMessageContaining("--spring.datasource.url");
        assertThatThrownBy(() -> RagIndexCli.rejectMissingProfileConfig(contextWithProfiles("dev", "ghost")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void profilesBackedByConfigFilesAreAccepted() {
        // 测试 classpath 中存在 application-test.yml；dev 的配置在 main 资源中
        assertThatCode(() -> RagIndexCli.rejectMissingProfileConfig(contextWithProfiles("test"))).doesNotThrowAnyException();
        assertThatCode(() -> RagIndexCli.rejectMissingProfileConfig(contextWithProfiles("dev"))).doesNotThrowAnyException();
        assertThatCode(() -> RagIndexCli.rejectMissingProfileConfig(contextWithProfiles(new String[0]))).doesNotThrowAnyException();
    }

    @Test
    void effectiveJdbcUrlIsReadFromTheLiveConnection() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metaData = mock(DatabaseMetaData.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metaData);
        when(metaData.getURL()).thenReturn("jdbc:mysql://127.0.0.1:3306/ai_interview?useUnicode=true");
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        when(context.getBean(DataSource.class)).thenReturn(dataSource);

        // 只输出连接串，密码是独立属性，不会出现
        assertThat(RagIndexCli.effectiveJdbcUrl(context)).isEqualTo("jdbc:mysql://127.0.0.1:3306/ai_interview?useUnicode=true");
    }

    @Test
    void optionsSeparateCliFlagsFromPassThroughProperties() {
        RagIndexCli.Options options = RagIndexCli.Options.parse(
                "build", "--collection", "knowledge_v1", "--report", "/tmp/r.json", "--resume-job-id", "12",
                "--spring.profiles.active=prod", "--rag.index.version=rag-v2");

        assertThat(options.command()).isEqualTo("build");
        assertThat(options.value("collection")).isEqualTo("knowledge_v1");
        assertThat(options.value("report")).isEqualTo("/tmp/r.json");
        assertThat(options.longValue("resume-job-id")).isEqualTo(12L);
        assertThat(options.springArgs()).containsExactly("--spring.profiles.active=prod", "--rag.index.version=rag-v2");
    }

    @Test
    void cleanupDefaultsToDryRunAndRequiresExplicitApply() {
        var dry=RagIndexCli.Options.parse("cleanup","--collection","isolated","--dry-run");
        assertThat(dry.command()).isEqualTo("cleanup"); assertThat(dry.value("apply")).isNull();
        var apply=RagIndexCli.Options.parse("cleanup","--collection","isolated","--apply");
        assertThat(apply.value("apply")).isEqualTo("true");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("cleanup","--collection","isolated","--apply","--dry-run"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RagIndexCli.Options.parse("verify","--collection","isolated","--apply"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void activationRequiresAnExplicitMaintenanceWindowAndExpectedTarget() {
        assertThatThrownBy(() -> RagIndexCli.Options.parse("activate", "--job-id", "1", "--expected-old", "old"))
                .hasMessageContaining("maintenance-confirmed");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("activate", "--job-id", "1", "--expected-old", "old", "--first-activation", "--maintenance-confirmed"))
                .hasMessageContaining("互斥");
        var first = RagIndexCli.Options.parse("activate", "--job-id", "1", "--first-activation", "--maintenance-confirmed");
        assertThat(first.longValue("job-id")).isEqualTo(1L);
        assertThatThrownBy(() -> RagIndexCli.Options.parse("verify", "--collection", "x", "--maintenance-confirmed"))
                .hasMessageContaining("激活选项");
    }

    @Test
    void optionsRejectWrongUsage() {
        assertThatThrownBy(() -> RagIndexCli.Options.parse())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("缺少命令");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("migrate", "--collection", "x"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("未知命令");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("build"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("--collection");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("verify", "--collection"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("缺少取值");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("alias-inspect", "knowledge_active"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("无法识别");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("build", "--collection", "x", "--resume-job-id", "abc"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("必须是整数");
        assertThatThrownBy(() -> RagIndexCli.Options.parse("alias-inspect", "--collection", "x"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("--alias");
    }
}
