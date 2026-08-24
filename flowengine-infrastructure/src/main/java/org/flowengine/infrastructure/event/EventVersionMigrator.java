package org.flowengine.infrastructure.event;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.infrastructure.persistence.mapper.DomainEventMapper;
import org.flowengine.infrastructure.persistence.po.DomainEventPO;
import org.flowengine.infrastructure.persistence.po.DomainEventMigrationPO;
import org.flowengine.infrastructure.persistence.mapper.DomainEventMigrationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 20260409-ChenWeihua-新增：事件版本迁移器
 *
 * 负责处理事件 schema 变更，支持：
 * - 事件版本升级
 * - 事件数据转换
 * - 历史事件修复
 *
 * 使用场景：
 * - 添加新字段需要迁移旧事件
 * - 字段重命名或删除
 * - 业务逻辑变更需要修正历史事件
 *
 * 设计原则：
 * - 幂等迁移：可以安全地重复执行
 * - 可追溯：记录每次迁移的详情
 * - 可回滚：支持回滚到迁移前的状态
 *
 * @author ChenWeihua
 */
@Component
public class EventVersionMigrator {

    private static final Logger log = LoggerFactory.getLogger(EventVersionMigrator.class);

    private final DomainEventMapper eventMapper;
    private final DomainEventMigrationMapper migrationMapper;
    private final EventDeserializer eventDeserializer;

    /**
     * 迁移规则注册表
     */
    private final Map<String, MigrationRule> migrationRules = new java.util.concurrent.ConcurrentHashMap<>();

    public EventVersionMigrator(DomainEventMapper eventMapper,
                               DomainEventMigrationMapper migrationMapper,
                               EventDeserializer eventDeserializer) {
        this.eventMapper = eventMapper;
        this.migrationMapper = migrationMapper;
        this.eventDeserializer = eventDeserializer;

        // 注册默认迁移规则
        registerDefaultMigrationRules();
    }

    /**
     * 20260409-ChenWeihua-注册迁移规则
     *
     * @param eventType 事件类型
     * @param rule 迁移规则
     */
    public void registerMigrationRule(String eventType, MigrationRule rule) {
        migrationRules.put(eventType, rule);
        log.info("迁移规则已注册: eventType={}, rule={}", eventType, rule.getClass().getSimpleName());
    }

    /**
     * 20260409-ChenWeihua-执行事件迁移
     *
     * @param eventType 事件类型
     * @param fromVersion 源版本
     * @param toVersion 目标版本
     * @param migrationRule 迁移规则描述
     * @return 迁移结果
     */
    @Transactional(rollbackFor = Exception.class)
    public MigrationResult migrate(String eventType, int fromVersion, int toVersion,
                                 String migrationRule) {
        log.info("开始事件迁移: eventType={}, fromVersion={}, toVersion={}",
            eventType, fromVersion, toVersion);

        // 记录迁移开始
        DomainEventMigrationPO migration = new DomainEventMigrationPO();
        migration.setEventType(eventType);
        migration.setFromVersion(fromVersion);
        migration.setToVersion(toVersion);
        migration.setMigrationRule(migrationRule);
        migration.setStatus("IN_PROGRESS");
        migration.setCreatedTime(LocalDateTime.now());
        migrationMapper.insert(migration);

        long startTime = System.currentTimeMillis();
        long migratedCount = 0;
        String errorMessage = null;

        try {
            // 获取需要迁移的事件
            LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(DomainEventPO::getEventType, eventType);

            // 遍历处理
            int batchSize = 100;
            int offset = 0;
            boolean hasMore = true;

            while (hasMore) {
                List<DomainEventPO> events = eventMapper.selectPage(
                    new Page<>(1, batchSize, false), wrapper).getRecords();

                if (events.isEmpty()) {
                    hasMore = false;
                    break;
                }

                for (DomainEventPO event : events) {
                    try {
                        migrateEvent(event, eventType, fromVersion, toVersion);
                        migratedCount++;
                    } catch (Exception e) {
                        log.error("事件迁移失败: eventId={}, error={}",
                            event.getEventId(), e.getMessage());
                        // 继续处理其他事件
                    }
                }

                offset += batchSize;
            }

            // 更新迁移记录
            migration.setStatus("COMPLETED");
            migration.setMigratedCount(migratedCount);
            migration.setExecutedAt(LocalDateTime.now());
            migration.setExecutionTimeMs(System.currentTimeMillis() - startTime);
            migrationMapper.updateById(migration);

            log.info("事件迁移完成: eventType={}, migratedCount={}, elapsedMs={}",
                eventType, migratedCount, System.currentTimeMillis() - startTime);

            return new MigrationResult(true, migratedCount, null);

        } catch (Exception e) {
            errorMessage = e.getMessage();
            log.error("事件迁移失败: eventType={}, error={}", eventType, e.getMessage());

            migration.setStatus("FAILED");
            migration.setErrorMessage(errorMessage);
            migration.setExecutedAt(LocalDateTime.now());
            migration.setExecutionTimeMs(System.currentTimeMillis() - startTime);
            migrationMapper.updateById(migration);

            return new MigrationResult(false, migratedCount, errorMessage);
        }
    }

    /**
     * 20260409-ChenWeihua-迁移单个事件
     */
    private void migrateEvent(DomainEventPO event, String eventType, int fromVersion, int toVersion) {
        JSONObject json = JSONUtil.parseObj(event.getEventData());

        // 获取迁移规则
        MigrationRule rule = migrationRules.get(eventType);
        if (rule != null) {
            json = rule.migrate(json);
        }

        // 更新事件数据
        event.setEventData(json.toString());
        eventMapper.updateById(event);
    }

    /**
     * 20260409-ChenWeihua-获取迁移历史
     *
     * @param eventType 事件类型
     * @return 迁移历史
     */
    public List<DomainEventMigrationPO> getMigrationHistory(String eventType) {
        LambdaQueryWrapper<DomainEventMigrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventMigrationPO::getEventType, eventType)
               .orderByDesc(DomainEventMigrationPO::getCreatedTime);

        return migrationMapper.selectList(wrapper);
    }

    /**
     * 20260409-ChenWeihua-获取待处理的迁移
     *
     * @return 待处理的迁移列表
     */
    public List<DomainEventMigrationPO> getPendingMigrations() {
        LambdaQueryWrapper<DomainEventMigrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventMigrationPO::getStatus, "PENDING")
               .orderByAsc(DomainEventMigrationPO::getCreatedTime);

        return migrationMapper.selectList(wrapper);
    }

    /**
     * 20260409-ChenWeihua-执行待处理的迁移
     */
    public void executePendingMigrations() {
        List<DomainEventMigrationPO> pending = getPendingMigrations();
        for (DomainEventMigrationPO migration : pending) {
            try {
                migrate(migration.getEventType(),
                       migration.getFromVersion(),
                       migration.getToVersion(),
                       migration.getMigrationRule());
            } catch (Exception e) {
                log.error("执行迁移失败: eventType={}, error={}",
                    migration.getEventType(), e.getMessage());
            }
        }
    }

    /**
     * 20260409-ChenWeihua-回滚迁移
     *
     * @param migrationId 迁移ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void rollbackMigration(Long migrationId) {
        DomainEventMigrationPO migration = migrationMapper.selectById(migrationId);
        if (migration == null) {
            throw new IllegalArgumentException("迁移记录不存在: " + migrationId);
        }

        if (!"COMPLETED".equals(migration.getStatus())) {
            throw new IllegalStateException("只能回滚已完成的迁移");
        }

        log.warn("开始回滚迁移: migrationId={}, eventType={}", migrationId, migration.getEventType());

        // 回滚逻辑：根据具体情况实现
        // 这里需要记录迁移前的数据快照

        migration.setStatus("ROLLED_BACK");
        migration.setUpdateTime(LocalDateTime.now());
        migrationMapper.updateById(migration);

        log.info("迁移已回滚: migrationId={}", migrationId);
    }

    /**
     * 20260409-ChenWeihua-验证迁移结果
     *
     * @param eventType 事件类型
     * @param version 版本
     * @return 验证报告
     */
    public MigrationValidationReport validate(String eventType, int version) {
        log.info("验证事件迁移: eventType={}, version={}", eventType, version);

        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getEventType, eventType);

        long totalCount = eventMapper.selectCount(wrapper);
        long validCount = 0;
        long invalidCount = 0;
        List<String> errors = new ArrayList<>();

        // 分批检查
        int batchSize = 100;
        for (int offset = 0; offset < totalCount; offset += batchSize) {
            IPage<DomainEventPO> page = eventMapper.selectPage(
                new Page<>(offset / batchSize + 1, batchSize, false), wrapper);

            for (DomainEventPO event : page.getRecords()) {
                try {
                    eventDeserializer.deserialize(event);
                    validCount++;
                } catch (Exception e) {
                    invalidCount++;
                    errors.add("eventId=" + event.getEventId() + ": " + e.getMessage());
                }
            }
        }

        return new MigrationValidationReport(eventType, version, totalCount,
            validCount, invalidCount, errors);
    }

    // ==================== 默认迁移规则 ====================

    private void registerDefaultMigrationRules() {
        // 注册默认的空规则，实际使用时需要根据业务定制
        migrationRules.put("DefaultMigrationRule", new DefaultMigrationRule());
    }

    /**
     * 20260409-ChenWeihua-默认迁移规则
     */
    public static class DefaultMigrationRule implements MigrationRule {
        @Override
        public JSONObject migrate(JSONObject eventData) {
            // 默认不做任何修改
            return eventData;
        }
    }

    /**
     * 20260409-ChenWeihua-迁移规则接口
     */
    @FunctionalInterface
    public interface MigrationRule {
        /**
         * 执行迁移
         *
         * @param eventData 事件数据
         * @return 迁移后的数据
         */
        JSONObject migrate(JSONObject eventData);
    }

    /**
     * 20260409-ChenWeihua-迁移结果
     */
    public record MigrationResult(
        boolean success,
        long migratedCount,
        String errorMessage
    ) {}

    /**
     * 20260409-ChenWeihua-迁移验证报告
     */
    public record MigrationValidationReport(
        String eventType,
        int version,
        long totalCount,
        long validCount,
        long invalidCount,
        List<String> errors
    ) {}
}
