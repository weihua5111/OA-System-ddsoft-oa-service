package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndRelation;

import java.util.List;

/**
 * 20261115-chenweihua
 * 指标关系仓储端口（构成/关联/层级）。
 */
public interface IndRelationRepository {

    List<IndRelation> findByIndicatorId(String indicatorId);

    /** 按关系 id 保存（存在则更新，不存在则插入） */
    void save(String indicatorId, IndRelation relation);

    /** 逻辑删除指定关系 */
    void removeById(String indicatorId, String relationId);
}