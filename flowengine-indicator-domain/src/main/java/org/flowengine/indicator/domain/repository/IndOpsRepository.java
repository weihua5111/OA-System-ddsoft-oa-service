package org.flowengine.indicator.domain.repository;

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

import java.util.Collection;
import java.util.List;

/**
 * 20261115-chenweihua
 * 运营台账仓储端口（考核/场景/订阅/实时/采集/溯源/责任人/日志/公告）。
 */
public interface IndOpsRepository {

    /** 考核评分原始行（total 与 rank 由应用层现算） */
    List<IndAssessRow> findAssessScores();

    /** 监测场景（followed 按当前用户判定，由应用层装配） */
    List<IndScene> findScenes();

    /** 当前用户已关注的场景 id 集合 */
    List<String> findFollowedSceneIds(Long userId);

    /** 当前用户的订阅全量 */
    List<IndSubscription> findSubscriptions(Long userId);

    /** 实时值全量 */
    List<IndRealtimeItem> findRealtimeItems();

    /**
     * 20261115-chenweihua 按 id 精确取实时值（采集校验＋变更前快照用）。
     * 为什么不用 findRealtimeItems：任务书 §7.1 禁止接口里全表 SELECT，
     * 采集只关心本批 id，主键 IN 单查即可，空集合返回空列表不触库。
     */
    List<IndRealtimeItem> findRealtimeByIds(Collection<String> ids);

    /**
     * 批量 upsert 实时值（采集链路写入）：id 存在则合并更新非空字段（保留未提供的 name/unit/yoy/curve），
     * 否则新增。租户/更新时间戳由实现侧戳记，调用方只管业务字段。
     * 20261115-chenweihua 实现须走批量通道（任务书 §7.2 高频写不得逐条同步写库），
     * 且与调用方事务同提交同回滚（审计留痕原子性）。
     */
    void upsertRealtime(List<IndRealtimeItem> items);

    /**
     * 刷新首页统计快照（企业级口径单行，非样例表计数）：存在则更新、否则插入 id=1。
     * 返回落库后的快照（rate/demoCount 由应用层读侧口径补齐）。
     */
    IndHomeSummary refreshHomeStat(IndHomeSummary summary);

    /** 采集接入情况 */
    List<IndOpsIngestRow> findOpsIngests();

    /** 血缘溯源轨迹 */
    List<IndOpsTraceRow> findOpsTraces();

    /** 责任人清单 */
    List<IndMetaUser> findMetaUsers();

    /** 操作日志（按时间倒序） */
    List<IndMetaLog> findMetaLogs();

    /** 通知公告（按日期倒序） */
    List<IndNoticeItem> findNotices();

    /** 首页统计单行 */
    IndHomeSummary findHomeStat();

    /** 待办配置全量（按 sort_no 升序） */
    List<IndTodoConfig> findTodoConfigs();

    /** 更新领导评价得分/意见；单位不存在返回 false */
    boolean updateAssessScore(String unitId, Double score, String remark);

    /** 场景是否存在（未删除） */
    boolean sceneExists(String sceneId);

    /** 关注/取消关注场景（幂等） */
    void setSceneFollow(String sceneId, Long userId, boolean followed);

    /** 当前用户收藏的指标 id 全量（按收藏时间升序） */
    List<String> findFavoriteIds(Long userId);

    /** 收藏/取消收藏指标（幂等） */
    void setFavorite(String indicatorId, Long userId, boolean favorite);

    /** 按 id 查当前用户的订阅；不存在或非本人返回 null（启停不得跨用户操作） */
    IndSubscription findSubscriptionById(String id, Long userId);

    /** 按用户＋目标查既有订阅（重复订阅覆盖语义用）；不存在返回 null */
    IndSubscription findSubscriptionByTarget(Long userId, String targetType, String targetId);

    /** 保存订阅（id 存在则更新，否则插入）；userId 落归属列 */
    void saveSubscription(IndSubscription subscription, Long userId);

    /** 订阅启停 */
    void updateSubscriptionEnabled(String id, boolean enabled);

    /** 追加写操作审计日志（任务书 §7.4） */
    void appendLog(IndOpsLogEntry entry);
}
