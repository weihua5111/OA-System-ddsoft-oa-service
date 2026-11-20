package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndAssessRow;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.flowengine.indicator.domain.model.IndMetaLog;
import org.flowengine.indicator.domain.model.IndMetaUser;
import org.flowengine.indicator.domain.model.IndNoticeItem;
import org.flowengine.indicator.domain.model.IndOpsIngestRow;
import org.flowengine.indicator.domain.model.IndOpsLogEntry;
import org.flowengine.indicator.domain.model.IndOpsTraceRow;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.model.IndScene;
import org.flowengine.indicator.domain.model.IndSubscription;
import org.flowengine.indicator.domain.model.IndTodoConfig;
import org.flowengine.indicator.domain.repository.IndOpsRepository;
import org.flowengine.indicator.infrastructure.mapper.IndAssessScoreMapper;
import org.flowengine.indicator.infrastructure.mapper.IndFavoriteMapper;
import org.flowengine.indicator.infrastructure.mapper.IndMetaUserMapper;
import org.flowengine.indicator.infrastructure.mapper.IndHomeStatMapper;
import org.flowengine.indicator.infrastructure.mapper.IndNoticeMapper;
import org.flowengine.indicator.infrastructure.mapper.IndOpsIngestMapper;
import org.flowengine.indicator.infrastructure.mapper.IndOpsLogMapper;
import org.flowengine.indicator.infrastructure.mapper.IndOpsTraceMapper;
import org.flowengine.indicator.infrastructure.mapper.IndRealtimeMapper;
import org.flowengine.indicator.infrastructure.mapper.IndSceneFollowMapper;
import org.flowengine.indicator.infrastructure.mapper.IndSceneMapper;
import org.flowengine.indicator.infrastructure.mapper.IndSubscriptionMapper;
import org.flowengine.indicator.infrastructure.mapper.IndTodoConfigMapper;
import org.flowengine.indicator.infrastructure.persistence.IndAssessScorePO;
import org.flowengine.indicator.infrastructure.persistence.IndFavoritePO;
import org.flowengine.indicator.infrastructure.persistence.IndMetaUserPO;
import org.flowengine.indicator.infrastructure.persistence.IndHomeStatPO;
import org.flowengine.indicator.infrastructure.persistence.IndNoticePO;
import org.flowengine.indicator.infrastructure.persistence.IndOpsIngestPO;
import org.flowengine.indicator.infrastructure.persistence.IndOpsLogPO;
import org.flowengine.indicator.infrastructure.persistence.IndOpsTracePO;
import org.flowengine.indicator.infrastructure.persistence.IndRealtimePO;
import org.flowengine.indicator.infrastructure.persistence.IndSceneFollowPO;
import org.flowengine.indicator.infrastructure.persistence.IndScenePO;
import org.flowengine.indicator.infrastructure.persistence.IndSubscriptionPO;
import org.flowengine.indicator.infrastructure.persistence.IndTodoConfigPO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceModelConverter;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 20261115-chenweihua
 * 运营台账仓储实现。关注状态与订阅都按当前登录用户过滤（租户隔离由框架处理，不显式加 tenant 条件）。
 */
@RequiredArgsConstructor
@Repository
public class IndOpsRepositoryImpl implements IndOpsRepository {

    private final IndAssessScoreMapper assessScoreMapper;
    private final IndFavoriteMapper favoriteMapper;
    private final IndSceneMapper sceneMapper;
    private final IndSceneFollowMapper sceneFollowMapper;
    private final IndSubscriptionMapper subscriptionMapper;
    private final IndRealtimeMapper realtimeMapper;
    private final IndOpsIngestMapper opsIngestMapper;
    private final IndOpsTraceMapper opsTraceMapper;
    private final IndMetaUserMapper metaUserMapper;
    private final IndOpsLogMapper opsLogMapper;
    private final IndNoticeMapper noticeMapper;
    private final IndHomeStatMapper homeStatMapper;
    private final IndTodoConfigMapper todoConfigMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<IndAssessRow> findAssessScores() {
        return assessScoreMapper.selectList(Wrappers.<IndAssessScorePO>lambdaQuery()
                .orderByAsc(IndAssessScorePO::getUnitId))
                .stream()
                .map(IndGovernanceModelConverter::toAssessRow)
                .toList();
    }

    @Override
    public List<IndScene> findScenes() {
        return sceneMapper.selectList(Wrappers.<IndScenePO>lambdaQuery()
                .eq(IndScenePO::getDelFlag, NOT_DELETED)
                .orderByAsc(IndScenePO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toScene)
                .toList();
    }

    @Override
    public List<String> findFollowedSceneIds(Long userId) {
        return sceneFollowMapper.selectList(Wrappers.<IndSceneFollowPO>lambdaQuery()
                .eq(IndSceneFollowPO::getUserId, userId))
                .stream()
                .map(IndSceneFollowPO::getSceneId)
                .toList();
    }

    @Override
    public List<IndSubscription> findSubscriptions(Long userId) {
        return subscriptionMapper.selectList(Wrappers.<IndSubscriptionPO>lambdaQuery()
                .eq(IndSubscriptionPO::getUserId, userId)
                .eq(IndSubscriptionPO::getDelFlag, NOT_DELETED)
                .orderByAsc(IndSubscriptionPO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toSubscription)
                .toList();
    }

    @Override
    public List<IndRealtimeItem> findRealtimeItems() {
        return realtimeMapper.selectList(Wrappers.<IndRealtimePO>lambdaQuery()
                .orderByAsc(IndRealtimePO::getId))
                .stream()
                .map(IndGovernanceModelConverter::toRealtimeItem)
                .toList();
    }

    @Override
    public List<IndRealtimeItem> findRealtimeByIds(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return realtimeMapper.selectList(Wrappers.<IndRealtimePO>lambdaQuery()
                .in(IndRealtimePO::getId, ids)
                .orderByAsc(IndRealtimePO::getId))
            .stream()
            .map(IndGovernanceModelConverter::toRealtimeItem)
            .toList();
    }

    @Override
    public void upsertRealtime(List<IndRealtimeItem> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        java.time.LocalDateTime now = IndWriteSupport.now();
        String tenantId = IndWriteSupport.tenantId();
        // 20261115-chenweihua 一次主键 IN 判存在＋Db 批量写，替代逐条 selectById→update/insert
        // （500 条曾=1000 次 SQL 往返，任务书 §7.2 高频写须批量插入）。
        // 为什么用 Db 而不是 BaseMapper.insert(Collection)：后者走 MybatisBatch 独立会话自行 commit，
        // 会脱离调用方事务（审计写不同回滚）；Db 走 SpringCompatibleSet，BATCH 会话经
        // SpringManagedTransaction 借事务绑定连接（MybatisPlusConfig 与事务管理器共用 DataSource），
        // commit(!transaction) 对事务连接是 no-op，与本事务同提交同回滚（BaseMapperPlus 生产同通道）。
        // 并发新增同 id 由主键约束兜底抛 DuplicateKeyException，模块 advice 映真实 409（§7.2 幂等口径）。
        List<String> ids = items.stream().map(IndRealtimeItem::getId).toList();
        Set<String> existingIds = realtimeMapper.selectByIds(ids).stream()
            .map(IndRealtimePO::getId)
            .collect(Collectors.toSet());
        List<IndRealtimePO> toInsert = new ArrayList<>();
        List<IndRealtimePO> toUpdate = new ArrayList<>();
        for (IndRealtimeItem item : items) {
            IndRealtimePO po = IndGovernanceModelConverter.toRealtimePO(item);
            po.setUpdatedAt(now);
            if (existingIds.contains(po.getId())) {
                // 合并更新：updateById 默认跳过 null 字段，未提供的 name/unit/yoy/curve 保留原值；
                // 不改 tenantId（null 跳过），避免采集覆盖归属租户
                toUpdate.add(po);
            } else {
                // yoy 列 NOT NULL DEFAULT 0：显式兜底 0，不依赖全局字段策略
                if (po.getYoy() == null) {
                    po.setYoy(java.math.BigDecimal.ZERO);
                }
                po.setTenantId(tenantId);
                toInsert.add(po);
            }
        }
        if (!toUpdate.isEmpty()) {
            Db.updateBatchById(toUpdate);
        }
        if (!toInsert.isEmpty()) {
            Db.saveBatch(toInsert);
        }
    }

    @Override
    public List<IndOpsIngestRow> findOpsIngests() {
        return opsIngestMapper.selectList(Wrappers.<IndOpsIngestPO>lambdaQuery()
                .orderByAsc(IndOpsIngestPO::getSortNo))
                .stream()
                .map(IndGovernanceModelConverter::toOpsIngest)
                .toList();
    }

    @Override
    public List<IndOpsTraceRow> findOpsTraces() {
        return opsTraceMapper.selectList(Wrappers.<IndOpsTracePO>lambdaQuery()
                .orderByAsc(IndOpsTracePO::getSortNo))
                .stream()
                .map(IndGovernanceModelConverter::toOpsTrace)
                .toList();
    }

    @Override
    public List<IndMetaUser> findMetaUsers() {
        return metaUserMapper.selectList(Wrappers.<IndMetaUserPO>lambdaQuery()
                .orderByAsc(IndMetaUserPO::getSortNo))
                .stream()
                .map(IndGovernanceModelConverter::toMetaUser)
                .toList();
    }

    @Override
    public List<IndMetaLog> findMetaLogs() {
        return opsLogMapper.selectList(Wrappers.<IndOpsLogPO>lambdaQuery()
                .orderByDesc(IndOpsLogPO::getCreatedAt))
                .stream()
                .map(IndGovernanceModelConverter::toMetaLog)
                .toList();
    }

    @Override
    public List<IndNoticeItem> findNotices() {
        return noticeMapper.selectList(Wrappers.<IndNoticePO>lambdaQuery()
                .orderByDesc(IndNoticePO::getNoticeDate)
                .orderByDesc(IndNoticePO::getSortNo))
                .stream()
                .map(IndGovernanceModelConverter::toNotice)
                .toList();
    }

    @Override
    public IndHomeSummary findHomeStat() {
        IndHomeStatPO po = homeStatMapper.selectOne(Wrappers.<IndHomeStatPO>lambdaQuery()
                .orderByAsc(IndHomeStatPO::getId)
                .last("LIMIT 1"));
        return IndGovernanceModelConverter.toHomeSummary(po);
    }

    @Override
    public IndHomeSummary refreshHomeStat(IndHomeSummary summary) {
        IndHomeStatPO po = IndGovernanceModelConverter.toHomeStatPO(summary);
        IndHomeStatPO existing = homeStatMapper.selectOne(Wrappers.<IndHomeStatPO>lambdaQuery()
            .orderByAsc(IndHomeStatPO::getId)
            .last("LIMIT 1"));
        po.setUpdateTime(IndWriteSupport.now());
        if (existing != null) {
            po.setId(existing.getId());
            // 合并更新：计数列应用层已兜底非空必更新；deptStats/unitIngest 为 null 时跳过保留原值
            homeStatMapper.updateById(po);
        } else {
            po.setId(1);
            po.setTenantId(IndWriteSupport.tenantId());
            homeStatMapper.insert(po);
        }
        // 事务内回读落库行，返回真实持久化快照（含 JSON 反序列化的 deptStats/unitIngest）
        return findHomeStat();
    }

    @Override
    public List<IndTodoConfig> findTodoConfigs() {
        return todoConfigMapper.selectList(Wrappers.<IndTodoConfigPO>lambdaQuery()
                .orderByAsc(IndTodoConfigPO::getSortNo))
                .stream()
                .map(IndGovernanceModelConverter::toTodoConfig)
                .toList();
    }

    @Override
    public boolean updateAssessScore(String unitId, Double score, String remark) {
        IndAssessScorePO po = assessScoreMapper.selectOne(Wrappers.<IndAssessScorePO>lambdaQuery()
            .eq(IndAssessScorePO::getUnitId, unitId)
            .orderByDesc(IndAssessScorePO::getStatYear)
            .last("LIMIT 1"));
        if (po == null) {
            return false;
        }
        IndAssessScorePO patch = new IndAssessScorePO();
        patch.setId(po.getId());
        patch.setLeaderScore(score != null ? java.math.BigDecimal.valueOf(score) : null);
        patch.setLeaderRemark(remark);
        patch.setUpdateBy(IndWriteSupport.userId());
        patch.setUpdateTime(IndWriteSupport.now());
        assessScoreMapper.updateById(patch);
        return true;
    }

    @Override
    public boolean sceneExists(String sceneId) {
        Long count = sceneMapper.selectCount(Wrappers.<IndScenePO>lambdaQuery()
            .eq(IndScenePO::getId, sceneId)
            .eq(IndScenePO::getDelFlag, NOT_DELETED));
        return count != null && count > 0;
    }

    @Override
    public void setSceneFollow(String sceneId, Long userId, boolean followed) {
        if (followed) {
            Long count = sceneFollowMapper.selectCount(Wrappers.<IndSceneFollowPO>lambdaQuery()
                .eq(IndSceneFollowPO::getSceneId, sceneId)
                .eq(IndSceneFollowPO::getUserId, userId));
            if (count != null && count > 0) {
                return;
            }
            IndSceneFollowPO po = new IndSceneFollowPO();
            po.setSceneId(sceneId);
            po.setUserId(userId);
            po.setTenantId(IndWriteSupport.tenantId());
            po.setCreateTime(IndWriteSupport.now());
            sceneFollowMapper.insert(po);
        } else {
            // 关注表无 del_flag：取消关注物理删
            sceneFollowMapper.delete(Wrappers.<IndSceneFollowPO>lambdaQuery()
                .eq(IndSceneFollowPO::getSceneId, sceneId)
                .eq(IndSceneFollowPO::getUserId, userId));
        }
    }

    @Override
    public List<String> findFavoriteIds(Long userId) {
        return favoriteMapper.selectList(Wrappers.<IndFavoritePO>lambdaQuery()
                .eq(IndFavoritePO::getUserId, userId)
                .orderByAsc(IndFavoritePO::getCreateTime)
                .orderByAsc(IndFavoritePO::getId))
                .stream()
                .map(IndFavoritePO::getIndicatorId)
                .toList();
    }

    @Override
    public void setFavorite(String indicatorId, Long userId, boolean favorite) {
        if (favorite) {
            Long count = favoriteMapper.selectCount(Wrappers.<IndFavoritePO>lambdaQuery()
                .eq(IndFavoritePO::getUserId, userId)
                .eq(IndFavoritePO::getIndicatorId, indicatorId));
            if (count != null && count > 0) {
                return;
            }
            IndFavoritePO po = new IndFavoritePO();
            po.setUserId(userId);
            po.setIndicatorId(indicatorId);
            po.setTenantId(IndWriteSupport.tenantId());
            po.setCreateTime(IndWriteSupport.now());
            favoriteMapper.insert(po);
        } else {
            // 收藏表无 del_flag：取消收藏物理删
            favoriteMapper.delete(Wrappers.<IndFavoritePO>lambdaQuery()
                .eq(IndFavoritePO::getUserId, userId)
                .eq(IndFavoritePO::getIndicatorId, indicatorId));
        }
    }

    @Override
    public IndSubscription findSubscriptionById(String id, Long userId) {
        if (id == null || id.isBlank() || userId == null) {
            return null;
        }
        IndSubscriptionPO po = subscriptionMapper.selectOne(Wrappers.<IndSubscriptionPO>lambdaQuery()
            .eq(IndSubscriptionPO::getId, id)
            .eq(IndSubscriptionPO::getUserId, userId)
            .eq(IndSubscriptionPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1"));
        return IndGovernanceModelConverter.toSubscription(po);
    }

    @Override
    public IndSubscription findSubscriptionByTarget(Long userId, String targetType, String targetId) {
        IndSubscriptionPO po = subscriptionMapper.selectOne(Wrappers.<IndSubscriptionPO>lambdaQuery()
            .eq(IndSubscriptionPO::getUserId, userId)
            .eq(IndSubscriptionPO::getTargetType, targetType)
            .eq(IndSubscriptionPO::getTargetId, targetId)
            .eq(IndSubscriptionPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1"));
        return IndGovernanceModelConverter.toSubscription(po);
    }

    @Override
    public void saveSubscription(IndSubscription subscription, Long userId) {
        IndSubscriptionPO po = IndGovernanceModelConverter.toSubscriptionPO(subscription);
        po.setUserId(userId);
        IndSubscriptionPO existing = po.getId() != null ? subscriptionMapper.selectById(po.getId()) : null;
        if (existing != null && NOT_DELETED.equals(existing.getDelFlag())) {
            po.setUpdateBy(IndWriteSupport.userId());
            po.setUpdateTime(IndWriteSupport.now());
            subscriptionMapper.updateById(po);
            return;
        }
        if (po.getId() == null || po.getId().isBlank()) {
            po.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
        }
        po.setDelFlag(NOT_DELETED);
        po.setTenantId(IndWriteSupport.tenantId());
        po.setVersion(0);
        Long operator = IndWriteSupport.userId();
        java.time.LocalDateTime now = IndWriteSupport.now();
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        subscriptionMapper.insert(po);
    }

    @Override
    public void updateSubscriptionEnabled(String id, boolean enabled) {
        IndSubscriptionPO po = new IndSubscriptionPO();
        po.setId(id);
        po.setEnabled(enabled ? "1" : "0");
        po.setUpdateBy(IndWriteSupport.userId());
        po.setUpdateTime(IndWriteSupport.now());
        subscriptionMapper.updateById(po);
    }

    @Override
    public void appendLog(IndOpsLogEntry entry) {
        IndOpsLogPO po = new IndOpsLogPO();
        po.setUserId(entry.getUserId());
        po.setUserName(entry.getUserName());
        po.setDept(entry.getDept());
        po.setAction(entry.getAction());
        po.setObjectType(entry.getObjectType());
        po.setObjectId(entry.getObjectId());
        po.setBeforeJson(entry.getBeforeJson());
        po.setAfterJson(entry.getAfterJson());
        po.setIp(entry.getIp());
        po.setCreatedAt(IndWriteSupport.now());
        po.setTenantId(IndWriteSupport.tenantId());
        opsLogMapper.insert(po);
    }
}
