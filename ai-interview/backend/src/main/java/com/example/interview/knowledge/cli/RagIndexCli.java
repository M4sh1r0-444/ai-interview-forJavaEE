package com.example.interview.knowledge.cli;

import com.example.interview.common.config.RagProperties;
import com.example.interview.common.util.JsonUtils;
import com.example.interview.knowledge.model.IndexManifest;
import com.example.interview.knowledge.model.IndexReport;
import com.example.interview.knowledge.service.IndexCommandException;
import com.example.interview.knowledge.service.KnowledgeIndexService;
import com.example.interview.knowledge.service.KnowledgeActivationService;
import com.example.interview.knowledge.mapper.KnowledgeIndexJobMapper;
import com.example.interview.knowledge.vector.VectorStore;
import com.example.interview.knowledge.vector.VectorStoreException;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 独立索引命令入口（公共契约 P1-06）。通过 qa/rag_index.sh 调用，不需要使用者自行拼 classpath：
 *
 * <pre>
 * bash ai-interview/qa/rag_index.sh build --collection knowledge_v1 --report /tmp/rag-p1-build.json
 * bash ai-interview/qa/rag_index.sh verify --collection knowledge_v1 --report /tmp/rag-p1-verify.json
 * bash ai-interview/qa/rag_index.sh alias-inspect --alias knowledge_active
 * </pre>
 *
 * <p>退出码：0 全部通过；1 执行未通过（部分失败、缺配置、对账失败、别名未绑定）；2 用法错误。
 * build 失败时报告保留可恢复的 jobId。</p>
 *
 * <p>正常应用的打包 main class 仍是 InterviewApplication（pom 已显式固定）；本类由
 * Spring Boot 的 PropertiesLauncher 以 {@code loader.main} 指定启动。</p>
 */
public final class RagIndexCli {

    static final int EXIT_OK = 0;
    static final int EXIT_FAILED = 1;
    static final int EXIT_USAGE = 2;

    private RagIndexCli() {
    }

    /**
     * 构建索引命令专用的 {@link SpringApplication}。必须经由此入口启动：classpath 上存在 Servlet
     * 容器，若不显式声明「非 Web」，上下文会因缺少 WebServerFactory 而启动失败。
     * 默认属性优先级最低，可被命令行 / 环境变量 / profile 覆盖。
     */
    static SpringApplication application() {
        SpringApplication app = new SpringApplication(RagIndexCliConfig.class);
        app.setDefaultProperties(Map.of(
                "spring.main.web-application-type", "none",
                "spring.main.banner-mode", "off",
                "spring.main.log-startup-info", "false",
                "mybatis-plus.global-config.banner", "false",   // 命令输出不混入 MyBatis-Plus 的 ASCII banner
                // dev profile 默认对本包开 DEBUG，会把 SQL 参数（含知识内容）打到控制台；命令输出保持 INFO
                "logging.level.com.example.interview", "INFO",
                "logging.level.com.example.interview.knowledge.mapper", "INFO",
                "rag.cli.enabled", "true"));
        return app;
    }

    public static void main(String[] args) {
        Options options;
        try {
            options = Options.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("用法错误：" + e.getMessage());
            System.err.println(Options.USAGE);
            System.exit(EXIT_USAGE);
            return;
        }
        SpringApplication app = application();
        int exit;
        try (ConfigurableApplicationContext context = app.run(options.springArgs())) {
            exit = execute(context, options);
        } catch (IndexCommandException | VectorStoreException e) {
            System.err.println("索引命令失败：" + e.getMessage());
            exit = EXIT_FAILED;
        } catch (IllegalArgumentException e) {
            // 用法层面的拒绝（如请求了运行时并不存在的 profile）：不执行任何命令
            System.err.println("用法错误：" + e.getMessage());
            exit = EXIT_USAGE;
        }
        System.exit(exit);
    }

    static int execute(ConfigurableApplicationContext context, Options options) {
        rejectMissingProfileConfig(context);
        KnowledgeIndexService service = context.getBean(KnowledgeIndexService.class);
        // 写操作前显眼地给出实际生效的目标数据库，避免连错库而不自知（连接串不含密码）
        System.out.println("目标数据库：" + effectiveJdbcUrl(context)
                + "（profile：" + String.join(",", context.getEnvironment().getActiveProfiles()) + "）");
        if ("activate".equals(options.command) || "activation-check".equals(options.command)) {
            var activation = new KnowledgeActivationService(service, context.getBean(KnowledgeIndexJobMapper.class),
                    context.getBean(VectorStore.class), context.getBean(RagProperties.class), context.getBean(DataSource.class));
            var result = activation.activate(options.longValue("job-id"), options.value("expected-old"),
                    "true".equals(options.value("first-activation")),
                    "true".equals(options.value("maintenance-confirmed")), "activation-check".equals(options.command));
            writeReport(options.value("report"), result);
            System.out.println(JsonUtils.toJson(result));
            return Boolean.TRUE.equals(result.get("passed")) ? EXIT_OK : EXIT_FAILED;
        }
        IndexReport report;
        if ("build".equals(options.command)) {
            report = service.build(new KnowledgeIndexService.BuildCommand(
                    options.value("collection"), options.longValue("resume-job-id")));
        } else if ("cleanup".equals(options.command)) {
            report = service.cleanup(options.value("collection"), "true".equals(options.value("apply")));
        } else if ("verify".equals(options.command)) {
            report = service.verify(options.value("collection"));
        } else {
            report = inspectAlias(context, options.value("alias"));
        }
        writeReport(options.value("report"), report);
        print(report);
        return report.isPassed() ? EXIT_OK : EXIT_FAILED;
    }

    /**
     * 打包 jar 不包含测试配置：请求 {@code test} 等 classpath 中并不存在的 profile 时，
     * 数据源会<b>静默回落</b>到 application.yml 的默认库（实际库）。这种情况一律拒绝执行。
     */
    static void rejectMissingProfileConfig(ConfigurableApplicationContext context) {
        for (String profile : context.getEnvironment().getActiveProfiles()) {
            boolean present = new ClassPathResource("application-" + profile + ".yml").exists()
                    || new ClassPathResource("application-" + profile + ".yaml").exists()
                    || new ClassPathResource("application-" + profile + ".properties").exists();
            if (!present) {
                throw new IllegalArgumentException("激活的 profile '" + profile + "' 在当前运行环境（打包 jar）中没有对应配置"
                        + "（application-" + profile + ".yml），数据源会静默回落到默认库。"
                        + "请改用 --spring.datasource.url 显式指定目标数据库。");
            }
        }
    }

    static String effectiveJdbcUrl(ConfigurableApplicationContext context) {
        try (Connection connection = context.getBean(DataSource.class).getConnection()) {
            return connection.getMetaData().getURL();
        } catch (SQLException e) {
            return "未知（" + e.getMessage() + "）";
        }
    }

    private static IndexReport inspectAlias(ConfigurableApplicationContext context, String alias) {
        KnowledgeIndexService service = context.getBean(KnowledgeIndexService.class);
        RagProperties properties = context.getBean(RagProperties.class);
        IndexReport report = IndexReport.now("ALIAS_INSPECT");
        report.setCollection(alias);
        report.setEmbeddingProvider(service.profile().providerId());
        report.setModel(service.profile().model());
        report.setDimensions(service.profile().dimensions());
        report.setEmbeddingFingerprint(service.profile().fingerprint());
        report.setIndexVersion(properties.getIndex().getVersion());
        String target = service.resolveAlias(alias);
        report.setAliasTarget(target);
        if (target == null) {
            report.setErrorSummary("别名 " + alias + " 未绑定任何 collection");
            report.setPassed(false);
            return report;
        }
        IndexManifest manifest = service.describeCollection(target);
        report.setActualSegments((int) manifest.points());
        report.setPassed(true);
        return report;
    }

    private static void print(IndexReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(report.getKind()).append("] collection=").append(report.getCollection());
        if (report.getJobId() != null) {
            sb.append(" jobId=").append(report.getJobId()).append(" jobStatus=").append(report.getJobStatus());
            if (report.isResumed()) {
                sb.append(" (resumed)");
            }
        }
        if (report.getAliasTarget() != null) {
            sb.append(" -> ").append(report.getAliasTarget())
                    .append("（维度 ").append(report.getDimensions()).append("，points ").append(report.getActualSegments()).append("）");
        }
        sb.append('\n');
        if (report.getErrorCode() != null) {
            sb.append("  错误：").append(report.getErrorCode()).append(" — ").append(report.getErrorSummary()).append('\n');
        }
        if (report.getErrorSummary() != null && report.getErrorCode() == null) {
            sb.append("  ").append(report.getErrorSummary()).append('\n');
        }
        if (!"ALIAS_INSPECT".equals(report.getKind())) {
            sb.append("  来源 ").append(report.getSourceTotal())
                    .append("：成功 ").append(report.getSuccessSources())
                    .append("，失败 ").append(report.getFailedSources())
                    .append("，跳过 ").append(report.getSkippedSources()).append('\n');
            sb.append("  对账：一致来源 ").append(report.getConsistentSources())
                    .append("，段数预期 ").append(report.getExpectedSegments())
                    .append(" / 实际 ").append(report.getActualSegments())
                    .append("；缺失来源 ").append(report.getMissingSources())
                    .append("，过期来源 ").append(report.getStaleSources())
                    .append("，多余来源 ").append(report.getExtraSources()).append('\n');
            if (report.isNeedsCatchUp()) {
                sb.append("  需要补齐：扫描上界之后新增 ").append(report.getNewSourcesSinceScan())
                        .append(" 个来源，或构建期间来源已变化").append('\n');
            }
            printIssues(sb, "失败来源", report.getFailed());
            printIssues(sb, "跳过来源", report.getSkipped());
            printIssues(sb, "缺失来源", report.getMissing());
            printIssues(sb, "过期来源", report.getStale());
            printIssues(sb, "多余来源", report.getExtra());
        }
        sb.append("  fingerprint=").append(report.getEmbeddingFingerprint())
                .append(" provider=").append(report.getEmbeddingProvider())
                .append(" model=").append(report.getModel()).append('/').append(report.getDimensions())
                .append(" 耗时 ").append(report.getDurationMs()).append("ms")
                .append(" 结果=").append(report.isPassed() ? "PASS" : "FAIL").append('\n');
        System.out.print(sb);
    }

    private static void printIssues(StringBuilder sb, String label, List<IndexReport.SourceIssue> issues) {
        if (issues.isEmpty()) {
            return;
        }
        sb.append("  ").append(label).append("（").append(issues.size()).append("）：\n");
        for (IndexReport.SourceIssue issue : issues) {
            sb.append("    - #").append(issue.getChunkId()).append(' ').append(issue.getTitle())
                    .append("：").append(issue.getDetail()).append('\n');
        }
    }

    static void writeReport(String path, Object report) {
        if (path == null || path.isBlank()) {
            return;
        }
        try {
            Path target = Path.of(path);
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            Files.writeString(target, JsonUtils.mapper().writerWithDefaultPrettyPrinter().writeValueAsString(report),
                    StandardCharsets.UTF_8);
            System.out.println("报告已写入 " + target.toAbsolutePath());
        } catch (Exception e) {
            throw new IllegalStateException("报告写入失败：" + path, e);
        }
    }

    /** 命令行选项：CLI 自有选项在此消费，其余 {@code --key=value} 参数原样透传给 Spring。 */
    static final class Options {

        static final String USAGE = """
                用法：
                  rag_index.sh build --collection <物理collection> [--report <json>] [--resume-job-id <id>]
                  rag_index.sh verify --collection <collection> [--report <json>]
                  rag_index.sh cleanup --collection <物理collection> [--dry-run | --apply] [--report <json>]
                  rag_index.sh alias-inspect --alias <alias> [--report <json>]
                  rag_index.sh activate|activation-check --job-id <id> (--expected-old <collection>|--first-activation)
                    --maintenance-confirmed [--report <json>]
                其它 --key=value 参数（如 --spring.profiles.active=prod）原样透传给 Spring。""";

        private final String command;
        private final Map<String, String> values = new HashMap<>();
        private final List<String> springArgs = new ArrayList<>();

        private Options(String command) {
            this.command = command;
        }

        static Options parse(String... args) {
            if (args.length == 0 || "--help".equals(args[0]) || "-h".equals(args[0])) {
                throw new IllegalArgumentException("缺少命令");
            }
            Options options = new Options(args[0]);
            Set<String> keyArgs = Set.of("collection", "report", "resume-job-id", "alias", "job-id", "expected-old");
            for (int i = 1; i < args.length; i++) {
                String arg = args[i];
                if (!arg.startsWith("--")) {
                    throw new IllegalArgumentException("无法识别的参数：" + arg);
                }
                if (Set.of("--dry-run", "--apply", "--first-activation", "--maintenance-confirmed").contains(arg)) {
                    options.values.put(arg.substring(2),"true");
                    continue;
                }
                int eq = arg.indexOf('=');
                String key = eq > 0 ? arg.substring(2, eq) : arg.substring(2);
                String value = eq > 0 ? arg.substring(eq + 1)
                        : (++i < args.length ? args[i] : null);
                if (value == null) {
                    throw new IllegalArgumentException("选项 --" + key + " 缺少取值");
                }
                if (keyArgs.contains(key)) {
                    options.values.put(key, value);
                } else {
                    options.springArgs.add(arg.contains("=") ? arg : arg + "=" + value);
                }
            }
            String required = switch (options.command) {
                case "build", "verify", "cleanup" -> "collection";
                case "alias-inspect" -> "alias";
                case "activate", "activation-check" -> "job-id";
                default -> throw new IllegalArgumentException("未知命令：" + options.command);
            };
            if (!options.values.containsKey(required)) {
                throw new IllegalArgumentException(options.command + " 需要 --" + required);
            }
            if (options.values.containsKey("resume-job-id")) {
                options.longValue("resume-job-id");   // 用法错误在启动上下文、连接数据库之前就拒绝
            }
            if (options.values.containsKey("job-id")) {
                if (options.longValue("job-id") <= 0) throw new IllegalArgumentException("job-id 必须为正数");
            }
            boolean activation = Set.of("activate", "activation-check").contains(options.command);
            if (activation && (options.values.containsKey("expected-old") == options.values.containsKey("first-activation")))
                throw new IllegalArgumentException("必须指定 expected-old 或 first-activation，且互斥");
            if (activation && !options.values.containsKey("maintenance-confirmed"))
                throw new IllegalArgumentException("必须确认所有实例维护窗口 --maintenance-confirmed");
            if (!activation && (options.values.containsKey("job-id") || options.values.containsKey("expected-old")
                    || options.values.containsKey("first-activation") || options.values.containsKey("maintenance-confirmed")))
                throw new IllegalArgumentException("激活选项只适用于 activate/activation-check");
            if (options.values.containsKey("apply") && options.values.containsKey("dry-run"))
                throw new IllegalArgumentException("--apply 与 --dry-run 互斥");
            if (!"cleanup".equals(options.command) && (options.values.containsKey("apply") || options.values.containsKey("dry-run")))
                throw new IllegalArgumentException("清理选项只适用于 cleanup");
            return options;
        }

        String command() {
            return command;
        }

        String value(String key) {
            return values.get(key);
        }

        Long longValue(String key) {
            String value = values.get(key);
            if (value == null) {
                return null;
            }
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("--" + key + " 必须是整数：" + value);
            }
        }

        String[] springArgs() {
            return springArgs.toArray(new String[0]);
        }
    }
}
