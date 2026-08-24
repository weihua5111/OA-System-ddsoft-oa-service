package org.flowengine.infrastructure.event;

import cn.hutool.json.JSONUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.event.EventStore;
import org.flowengine.infrastructure.persistence.po.DomainEventPO;
import org.flowengine.infrastructure.persistence.po.DomainEventSnapshotPO;
import org.flowengine.infrastructure.persistence.mapper.DomainEventMapper;
import org.flowengine.infrastructure.persistence.mapper.DomainEventSnapshotMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 20260409-ChenWeihua-新增：事件存储 PostgreSQL 实现
 *
 * 基于 MyBatis-Plus 实现的 EventStore，支持：
 * - 事件追加
 * - 事件查询
 * - 快照存储
 * - 时间旅行查询
 *
 * 性能优化：
 * - 批量插入优化
 * - 索引优化
 * - 连接池优化
 *
 * @author ChenWeihua
 */
@Repository
public class PostgreSQLEventStore implements EventStore {

    private static final Logger log = LoggerFactory.getLogger(PostgreSQLEventStore.class);

    private final DomainEventMapper eventMapper;
    private final DomainEventSnapshotMapper snapshotMapper;
    private final EventDeserializer eventDeserializer;

    public PostgreSQLEventStore(DomainEventMapper eventMapper,
                               DomainEventSnapshotMapper snapshotMapper,
                               EventDeserializer eventDeserializer) {
        this.eventMapper = eventMapper;
        this.snapshotMapper = snapshotMapper;
        this.eventDeserializer = eventDeserializer;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void append(DomainEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("事件不能为空");
        }

        DomainEventPO po = DomainEventPO.fromDomainEvent(event);
        eventMapper.insert(po);

        log.debug("事件已存储: aggregateType={}, aggregateId={}, eventType={}, version={}",
            event.getAggregateType(), event.getAggregateId(), event.getEventType(), event.getVersion());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void append(List<DomainEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }

        List<DomainEventPO> pos = events.stream()
            .map(DomainEventPO::fromDomainEvent)
            .toList();

        // 批量插入
        for (DomainEventPO po : pos) {
            eventMapper.insert(po);
        }

        log.debug("批量事件已存储: count={}", events.size());
    }

    @Override
    public List<DomainEvent> getEvents(Long aggregateId) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .orderByAsc(DomainEventPO::getVersion);

        List<DomainEventPO> pos = eventMapper.selectList(wrapper);
        return convertToEvents(pos);
    }

    @Override
    public List<DomainEvent> getEvents(Long aggregateId, LocalDateTime since) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .ge(DomainEventPO::getOccurredAt, since)
               .orderByAsc(DomainEventPO::getVersion);

        List<DomainEventPO> pos = eventMapper.selectList(wrapper);
        return convertToEvents(pos);
    }

    @Override
    public List<DomainEvent> getEvents(Long aggregateId, LocalDateTime from, LocalDateTime to) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .ge(DomainEventPO::getOccurredAt, from)
               .le(DomainEventPO::getOccurredAt, to)
               .orderByAsc(DomainEventPO::getVersion);

        List<DomainEventPO> pos = eventMapper.selectList(wrapper);
        return convertToEvents(pos);
    }

    @Override
    public List<DomainEvent> getEventsSinceVersion(Long aggregateId, Long fromVersion) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .gt(DomainEventPO::getVersion, fromVersion)
               .orderByAsc(DomainEventPO::getVersion);

        List<DomainEventPO> pos = eventMapper.selectList(wrapper);
        return convertToEvents(pos);
    }

    @Override
    public Long getCurrentVersion(Long aggregateId) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .orderByDesc(DomainEventPO::getVersion)
               .last("LIMIT 1");

        DomainEventPO po = eventMapper.selectOne(wrapper);
        return po != null ? po.getVersion() : 0L;
    }

    @Override
    public boolean hasEvents(Long aggregateId) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .last("LIMIT 1");

        return eventMapper.selectOne(wrapper) != null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteEvents(Long aggregateId) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId);

        // 软删除
        eventMapper.delete(wrapper);
        log.info("事件已软删除: aggregateId={}", aggregateId);
    }

    // ==================== 快照相关方法 ====================

    /**
     * 20260409-ChenWeihua-新增：保存快照
     *
     * @param aggregateId 聚合根ID
     * @param aggregateType 聚合根类型
     * @param snapshotData 快照数据
     * @param version 版本号
     * @param tenantId 租户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveSnapshot(Long aggregateId, String aggregateType,
                             Map<String, Object> snapshotData, Long version, String tenantId) {
        DomainEventSnapshotPO po = new DomainEventSnapshotPO();
        po.setAggregateId(aggregateId);
        po.setAggregateType(aggregateType);
        po.setSnapshotData(JSONUtil.toJsonStr(snapshotData));
        po.setVersion(version);
        po.setTenantId(tenantId);
        po.setDeleted(false);

        snapshotMapper.insert(po);
        log.debug("快照已保存: aggregateType={}, aggregateId={}, version={}",
            aggregateType, aggregateId, version);
    }

    /**
     * 20260409-ChenWeihua-新增：获取最新快照
     *
     * @param aggregateId 聚合根ID
     * @return 快照数据
     */
    public Map<String, Object> getLatestSnapshot(Long aggregateId) {
        LambdaQueryWrapper<DomainEventSnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventSnapshotPO::getAggregateId, aggregateId)
               .eq(DomainEventSnapshotPO::getDeleted, false)
               .orderByDesc(DomainEventSnapshotPO::getVersion)
               .last("LIMIT 1");

        DomainEventSnapshotPO po = snapshotMapper.selectOne(wrapper);
        if (po == null) {
            return null;
        }

        return cn.hutool.json.JSONUtil.toBean(po.getSnapshotData(), Map.class);
    }

    /**
     * 20260409-ChenWeihua-新增：获取指定版本的快照
     *
     * @param aggregateId 聚合根ID
     * @param version 版本号
     * @return 快照数据
     */
    public Map<String, Object> getSnapshot(Long aggregateId, Long version) {
        LambdaQueryWrapper<DomainEventSnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventSnapshotPO::getAggregateId, aggregateId)
               .eq(DomainEventSnapshotPO::getVersion, version)
               .eq(DomainEventSnapshotPO::getDeleted, false)
               .last("LIMIT 1");

        DomainEventSnapshotPO po = snapshotMapper.selectOne(wrapper);
        if (po == null) {
            return null;
        }

        return cn.hutool.json.JSONUtil.toBean(po.getSnapshotData(), Map.class);
    }

    /**
     * 20260409-ChenWeihua-新增：删除指定聚合根的所有快照
     *
     * @param aggregateId 聚合根ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteSnapshots(Long aggregateId) {
        LambdaQueryWrapper<DomainEventSnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventSnapshotPO::getAggregateId, aggregateId);
        snapshotMapper.delete(wrapper);
    }

    // ==================== 私有方法 ====================

    private List<DomainEvent> convertToEvents(List<DomainEventPO> pos) {
        if (pos == null || pos.isEmpty()) {
            return new ArrayList<>();
        }

        return pos.stream()
            .map(po -> {
                try {
                    return eventDeserializer.deserialize(po);
                } catch (Exception e) {
                    log.error("事件反序列化失败: eventId={}, error={}",
                        po.getEventId(), e.getMessage());
                    return null;
                }
            })
            .filter(event -> event != null)
            .toList();
    }

    // ==================== 分页查询 ====================

    /**
     * 20260409-ChenWeihua-新增：分页查询事件
     *
     * @param aggregateId 聚合根ID
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    public IPage<DomainEvent> getEventsPaged(Long aggregateId, int pageNum, int pageSize) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .orderByDesc(DomainEventPO::getOccurredAt);

        Page<DomainEventPO> page = new Page<>(pageNum, pageSize);
        IPage<DomainEventPO> poPage = eventMapper.selectPage(page, wrapper);

        List<DomainEvent> events = convertToEvents(poPage.getRecords());

        Page<DomainEvent> resultPage = new Page<>(poPage.getCurrent(), poPage.getSize(), poPage.getTotal());
        resultPage.setRecords(events);
        return resultPage;
    }

    /**
     * 20260409-ChenWeihua-新增：查询指定时间点的状态
     *
     * @param aggregateId 聚合根ID
     * @param pointInTime 时间点
     * @return 事件列表
     */
    public List<DomainEvent> getEventsUntil(Long aggregateId, LocalDateTime pointInTime) {
        LambdaQueryWrapper<DomainEventPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DomainEventPO::getAggregateId, aggregateId)
               .eq(DomainEventPO::getDeleted, false)
               .le(DomainEventPO::getOccurredAt, pointInTime)
               .orderByAsc(DomainEventPO::getVersion);

        List<DomainEventPO> pos = eventMapper.selectList(wrapper);
        return convertToEvents(pos);
    }
}
