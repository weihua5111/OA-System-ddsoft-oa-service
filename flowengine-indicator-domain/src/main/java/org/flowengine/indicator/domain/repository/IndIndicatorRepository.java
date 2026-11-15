package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;

import java.util.List;

/**
 * 20261115-chenweihua
 * 指标字典仓储端口。过滤口径与演示层 matchIndicator 一致：
 * domain≠'全部'、status、monitorStatus 精确匹配，q 对 name/code/dept 小写包含。
 */
public interface IndIndicatorRepository {

    /** 按 id 查（含口径/tech/semantics），不存在返回 null */
    IndIndicator findById(String id);

    /**
     * 过滤 + 分页。无 sort 时 DB 分页（sort_no 升序）；
     * 有 sort 时带上限取回（字典量级小），由应用层内存排序后切片。
     * 不传 page/pageSize 返回全量。
     */
    IndPage<IndIndicator> findPage(IndQuery query);

    /** 全量指标（排序按 sort_no 升序）。供聚合类端点遍历用，不分页 */
    List<IndIndicator> findAll();

    /** 编码是否已被占用（excludeId 供更新时排除自身）；只统计未删除 */
    boolean existsByCode(String code, String excludeId);

    /** 新增（id 由调用方生成）；sortNo 追加到末尾 */
    void insert(IndIndicator ind);

    /** 按 id 全量更新 */
    void update(IndIndicator ind);

    /** 启用/停用 */
    void updateStatus(String id, String status);

    /** 更新目标值 */
    void updateTarget(String id, double target);

    /** 逻辑删除 */
    void softDelete(String id);

    /** 删除前引用检查：返回引用源名称（预警规则/场景），空列表表示可删 */
    List<String> findDeleteRefs(String id);

    /** 保存业务部门手工提示语（按 indicator_id upsert） */
    void saveHint(String indicatorId, String text, Long userId);
}