package org.flowengine.common.mybatis.diagnostics;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.core.env.Environment;

/**
 * 数据库连接失败启动分析器。
 * <p>
 * 【为什么注册成 FailureAnalyzer 而不是在各个 Bean 里 try-catch】
 * 数据库连不上时，失败会一路冒泡成 dataSource → transactionManager → 一串 BeanPostProcessor
 * → 最后停在 {@code meterRegistryPostProcessor} 上。这条链涉及的 Bean 分散在 Spring、
 * dynamic-datasource、MyBatis-Plus 里，不可能逐个改造。而 Spring Boot 的
 * FailureAnalyzer 是启动失败的最后一道统一出口：只要异常链里能找到数据库异常，
 * 就会在标准堆栈之后追加一段中文「Description + Action」，
 * 让人不必再翻几十层 Caused by 才能看出是数据库没启动。
 * <p>
 * 【为什么泛型取 Throwable】启动失败时最外层异常类型不固定（BeanCreationException /
 * UnsatisfiedDependencyException / ApplicationContextException 都出现过），
 * 只有用 Throwable 才能保证这个分析器一定被调用，再由内部自行沿 cause 链找数据库异常。
 * <p>
 * 注册位置：META-INF/spring.factories（与 flowengine-common-redis 的 Redis 分析器同一机制）
 */
public class DatabaseConnectionFailureAnalyzer extends AbstractFailureAnalyzer<Throwable> {

    private final Environment environment;

    public DatabaseConnectionFailureAnalyzer(Environment environment) {
        this.environment = environment;
    }

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, Throwable cause) {
        Throwable databaseFailure = DatabaseConnectionDiagnostics.findDatabaseFailure(rootFailure);
        if (databaseFailure == null) {
            // 不是数据库的问题，交回 Spring Boot 走默认输出
            return null;
        }

        String datasourceName = DatabaseConnectionDiagnostics.findDatasourceName(rootFailure);
        DatabaseTarget target = DatabaseTarget.from(environment, datasourceName);
        DatabaseConnectionDiagnostics.Diagnosis diagnosis =
                DatabaseConnectionDiagnostics.diagnose(target, databaseFailure);

        StringBuilder description = new StringBuilder();
        description.append(diagnosis.headline()).append('\n');
        description.append("数据源：").append(target.name())
                .append("（").append(target.product()).append("）").append('\n');
        description.append("连接地址：").append(target.address())
                .append("，库名 ").append(target.database().isEmpty() ? "（未读到）" : target.database())
                .append("，用户 ").append(target.username().isEmpty() ? "（未读到）" : target.username())
                .append("，密码 ").append(target.hasPassword()
                        ? "已配置(" + target.maskedPassword() + ")" : "未配置").append('\n');
        if (!target.jdbcUrl().isEmpty()) {
            description.append("连接串：").append(target.jdbcUrl()).append('\n');
        }
        description.append("判断依据：").append(diagnosis.detail()).append('\n');
        if (diagnosis.evidence() != null && !diagnosis.evidence().isBlank()) {
            description.append("驱动/服务端原话：").append(diagnosis.evidence()).append('\n');
        }
        description.append("（注：报错最外层那个 bean 名与本故障无关 —— 数据源失败会被 Spring 逐层包装成")
                .append(" transactionManager / meterRegistryPostProcessor 之类的报错，")
                .append("真因只在异常链最底部的 Caused by 里）");

        StringBuilder action = new StringBuilder();
        for (int i = 0; i < diagnosis.fixes().size(); i++) {
            action.append(i + 1).append(") ").append(diagnosis.fixes().get(i)).append('\n');
        }

        return new FailureAnalysis(description.toString(), action.toString(), cause);
    }
}
