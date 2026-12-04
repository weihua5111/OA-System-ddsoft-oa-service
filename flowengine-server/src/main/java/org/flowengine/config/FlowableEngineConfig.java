package org.flowengine.config;

import org.flowable.common.engine.api.delegate.event.FlowableEventListener;
import org.flowable.dmn.engine.DmnEngine;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.HistoryService;
import org.flowable.engine.ManagementService;
import org.flowable.engine.DynamicBpmnService;
import org.flowable.engine.IdentityService;
import org.flowable.spring.SpringProcessEngineConfiguration;
import org.flowengine.workflow.application.workflow.config.ChineseFontRegistrar;
import org.flowengine.workflow.infrastructure.workflow.listener.FlowableTaskEventListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Flowable ProcessEngine 手动配置类。
 *
 * <p>由于 flowable-spring-boot-starter-engine 在阿里云仓库不可用，
 * 使用原生 API 手动构建 ProcessEngine 及其核心服务。
 *
 * <p>配置开关：flowengine.flowable.config.enabled（默认true）
 *
 */
@Configuration
public class FlowableEngineConfig {

    private static final Logger log = LoggerFactory.getLogger(FlowableEngineConfig.class);

    /**
     * 创建 Flowable ProcessEngine。
     *
     * <p> 修复：由 createStandaloneProcessEngineConfiguration() 改为
     * {@link SpringProcessEngineConfiguration}，并注入与业务侧同一个事务管理器
     * （MybatisPlusConfig 声明的 DataSourceTransactionManager）。
     *
     * <p>根因：standalone 配置只 setDataSource、没有事务管理器，引擎在 taskService.complete 时
     * 自开连接独立提交；而业务侧 completeTask 处于 Spring 事务中。一旦提交后处理（写下一步待办等）
     * 失败，业务回滚但引擎已提交，永久留下「引擎已推进、业务待办没跟上」的脱节数据。
     *
     * <p>改为 Spring 配置后，引擎命令拦截器链加入 SpringTransactionInterceptor（默认 REQUIRED）：
     * 存在外层 @Transactional 时引擎复用同一连接与事务，与业务写入同提交同回滚；
     * 无外层事务时引擎按命令自开事务，读查询等场景行为与旧版一致。
     *
     * @param dataSource Spring 数据源（与 MyBatis-Plus 共用）
     * @param transactionManager Spring 事务管理器（与业务侧同一个 Bean）
     * @param applicationContext Spring 上下文（供 BPMN 中 ${bean} 表达式解析使用）
     * @param flowableTaskEventListener Flowable任务事件监听器
     * @param chineseFontRegistrar 中文字体注册器（仅用于保证字体先于引擎解析完成，见方法体注释）
     * @return ProcessEngine 实例
     */
    @Bean
    public ProcessEngine processEngine(DataSource dataSource,
                                       PlatformTransactionManager transactionManager,
                                       ApplicationContext applicationContext,
                                       FlowableTaskEventListener flowableTaskEventListener,
                                       ObjectProvider<ChineseFontRegistrar> chineseFontRegistrar) {
        // 显式触发注册器初始化（@PostConstruct 完成字体注册与族名解析）：
        // 用 ObjectProvider 而不是直接注入，是为了在「工作流模块未装配」时仍能启动，不会因缺 Bean 失败。
        chineseFontRegistrar.getIfAvailable();
        SpringProcessEngineConfiguration configuration = new SpringProcessEngineConfiguration();

        configuration.setDataSource(dataSource);
        // P0-1 核心：与业务共享事务管理器 → 引擎推进与业务写入原子提交/回滚
        configuration.setTransactionManager(transactionManager);
        configuration.setApplicationContext(applicationContext);
        // 再次升级失败，问题不在 schemaCheckVersion 而是：
        //   现象：act_ru_task 等表里 SCOPE_ID_ 等列已存在（你之前的 sql 一次性建好），
        //         Flowable 8.0 自带 upgrade 不带 IF NOT EXISTS，跑 ALTER TABLE ADD COLUMN 就 abort。
        //   而且 stack trace 显示走的是 schemaUpdate 路径，说明可能是子引擎(cmmn/dmn/form/content/app)
        //         仍在跑 schema upgrade。本配置无法直接干预子引擎。
        //
        //   解决：
        //   1) 用字符串 "none"（OSS 兼容值）跳过所有 schema 操作 —— SchemaOperationsEngineBuild
        //      的 if/else 链都不匹配 "none"，什么也不做。
        //   2) act_ge_property 已 seed 7 行 schema.version = '8.0.0.0'，
        //      数据库结构已对齐 Flowable 8.0.0.0，因此可以安全跳过。
        configuration.setDatabaseSchemaUpdate("none");
        // Flowable 7+/8+ 已合并 JobExecutor 与 AsyncExecutor，
        // 只需要一个开关：setAsyncExecutorActivate(boolean)
        // （旧的 setAsyncExecutorEnabled / setJobExecutorActivate 已删除/重命名）
        configuration.setAsyncExecutorActivate(false);

        // 注册 Flowable 事件监听器
        List<FlowableEventListener> eventListeners = new ArrayList<>();
        eventListeners.add(flowableTaskEventListener);
        configuration.setEventListeners(eventListeners);

        // 让 Flowable 部署时自动画的 PNG 也用中文字体（中文友好）。
        // 字体名由 ChineseFontRegistrar 在启动时解析（外部配置 → classpath:font/*.ttf → 系统 CJK 字体），
        // 仓库不再内置任何字体文件。把中文/标注/连线字体统一成同一个族名，避免三类文字字形不一致。
        // 【顺序保证】本方法参数里显式依赖 ChineseFontRegistrar，Spring 会先完成它的 @PostConstruct
        // （字体注册 + 族名解析），再执行这里的 setXxxFontName，避免拿到回退值。
        String diagramFont = ChineseFontRegistrar.fontName();
        configuration.setActivityFontName(diagramFont);
        configuration.setLabelFontName(diagramFont);
        configuration.setAnnotationFontName(diagramFont);
        log.info("Flowable 引擎已设置中文字体: activity/label/annotation = {}, source = {}",
                diagramFont, ChineseFontRegistrar.resolvedSource());

        log.info("Flowable ProcessEngine 配置完成，已注册任务事件监听器: {}",
                flowableTaskEventListener.getClass().getSimpleName());

        return configuration.buildProcessEngine();
    }

    /**
     * 获取 RepositoryService。
     * <p>用于管理流程定义和部署。
     */
    @Bean
    public RepositoryService repositoryService(ProcessEngine processEngine) {
        return processEngine.getRepositoryService();
    }

    /**
     * 获取 RuntimeService。
     * <p>用于管理流程实例。
     */
    @Bean
    public RuntimeService runtimeService(ProcessEngine processEngine) {
        return processEngine.getRuntimeService();
    }

    /**
     * 获取 TaskService。
     * <p>用于管理任务。
     */
    @Bean
    public TaskService taskService(ProcessEngine processEngine) {
        return processEngine.getTaskService();
    }

    /**
     * 获取 HistoryService。
     * <p>用于查询历史数据。
     */
    @Bean
    public HistoryService historyService(ProcessEngine processEngine) {
        return processEngine.getHistoryService();
    }

    /**
     * 获取 ManagementService。
     * <p>用于管理操作。
     */
    @Bean
    public ManagementService managementService(ProcessEngine processEngine) {
        return processEngine.getManagementService();
    }

    /**
     * 获取 DynamicBpmnService。
     * <p>用于动态修改流程。
     */
    @Bean
    public DynamicBpmnService dynamicBpmnService(ProcessEngine processEngine) {
        return processEngine.getDynamicBpmnService();
    }

    /**
     * 获取 IdentityService。
     * <p>用于用户和组管理。
     */
    @Bean
    public IdentityService identityService(ProcessEngine processEngine) {
        return processEngine.getIdentityService();
    }

    /**
     * 创建 Flowable DMN Engine。
     * <p>使用 StandaloneDmnEngineConfiguration，共享同一个 DataSource。
     * 自动创建 ACT_DMN_* 表（17张）。
     * BPMN 流程中的 BusinessRuleTask 通过 flowable:decisionKey 属性引用决策表自动执行。
     */
    @Bean
    public DmnEngine dmnEngine(DataSource dataSource) {
        org.flowable.dmn.engine.impl.cfg.StandaloneDmnEngineConfiguration dmnConfig =
                new org.flowable.dmn.engine.impl.cfg.StandaloneDmnEngineConfiguration();
        dmnConfig.setDataSource(dataSource);
        // 与 processEngine 保持 "none"，跳过所有 schema 操作（依赖 dmn.schema.version 已 seed）。
        dmnConfig.setDatabaseSchemaUpdate("none");
        log.info("Flowable DMN Engine 配置完成");
        return dmnConfig.buildDmnEngine();
    }

    /**
     * Flowable 8.0 在 database-schema-update=none 下不会自动 seed
     * ACT_GE_PROPERTY.next.dbid，导致首次部署时 DbIdGenerator.getNewBlock() 抛 NPE
     * （Cannot invoke "PropertyEntity.getValue()" because "property" is null）。
     *
     * <p>本 Runner 在 processEngine bean 初始化之后立刻检查并补种 next.dbid，
     * 覆盖以下三种运维场景：
     * <ul>
     *   <li>全新空库（运维跳过了 SQL 里的 INSERT）</li>
     *   <li>truncate act_ge_property 后恢复</li>
     *   <li>从备份还原但备份里恰好缺这条记录</li>
     * </ul>
     *
     * <p>已存在则跳过（ON CONFLICT DO NOTHING + value_ > 1 不覆盖，避免回退 ID block）。
     * 表本身不存在时静默退出（让上层报错更明确）。
     *
     * <p>必须在 processEngine 之后跑，所以加了 @Order 排在 ApplicationRunner 链末尾。
     */
    @Bean
    @Order(Integer.MIN_VALUE)
    public ApplicationRunner seedFlowableNextDbid(DataSource dataSource) {
        return (ApplicationArguments args) -> {
            try (Connection conn = dataSource.getConnection()) {
                Integer current = readNextDbid(conn);
                if (current != null && current > 1) {
                    log.info("[Flowable] next.dbid 已存在 (value={}), 跳过 seed", current);
                    return;
                }
                int affected = upsertNextDbid(conn, current == null ? 1 : Math.max(current, 1));
                log.info("[Flowable] 自动 seed next.dbid 成功, affected={}, previous={}",
                        affected, current);
            } catch (Exception ex) {
                // 表还不存在（首次启动且 SQL 未执行）——让 Flyway / 业务层报错更明确，不要吞掉。
                log.warn("[Flowable] 自动 seed next.dbid 失败（可能 act_ge_property 表不存在），"
                        + "首次部署时仍会 NPE。请检查 SQL 是否已执行: {}", ex.getMessage());
            }
        };
    }

    private Integer readNextDbid(Connection conn) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT value_ FROM act_ge_property WHERE name_ = 'next.dbid'");
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                return null;
            }
            return Integer.parseInt(rs.getString(1));
        }
    }

    private int upsertNextDbid(Connection conn, int seedValue) throws Exception {
        // ON CONFLICT (name_) 保证幂等；DO NOTHING 避免覆盖现有递增 ID。
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO act_ge_property (name_, value_, rev_) VALUES ('next.dbid', ?, 1) "
                        + "ON CONFLICT (name_) DO NOTHING")) {
            ps.setInt(1, seedValue);
            return ps.executeUpdate();
        }
    }
}
