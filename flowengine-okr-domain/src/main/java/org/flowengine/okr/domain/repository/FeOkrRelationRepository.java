package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.entity.FeOkrRelation;

import java.util.List;

/**
 * OKR 通用关联仓储（fe_okr_relation）。
 * <p>20261110-chenweihua：领域层端口，实现走 MyBatis-Plus 在 infrastructure。
 * <p>端口只暴露本功能真正用到的四种操作：按源查列表、按源+目标查重、插入、按 id 软删。
 * 不提供 update —— 关联没有可编辑字段，改关联的语义就是「删了再加」，
 * 与其留一个永远没人调（或调错）的整行更新，不如不声明。
 */
public interface FeOkrRelationRepository {

    /** 按主键查（只查未删除） */
    FeOkrRelation selectById(Long id);

    /** 某源对象的全部关联，按创建时间倒序 */
    List<FeOkrRelation> selectBySource(String sourceType, Long sourceId);

    /**
     * 判断一对关联是否已存在（未删除的）。
     * <p>正向查重用它挡重复；反向传参（target 当 source 查）用它挡「A→B 已存在时再建 B→A」的成环。
     */
    boolean existsByPair(String sourceType, Long sourceId, String targetType, Long targetId);

    /** 新增，返回主键 */
    Long insert(FeOkrRelation relation);

    /** 逻辑删除 */
    int deleteById(Long id);
}
