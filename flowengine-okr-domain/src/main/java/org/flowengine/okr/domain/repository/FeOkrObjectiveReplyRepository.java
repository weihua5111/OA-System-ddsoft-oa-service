package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.entity.FeOkrObjectiveReply;

import java.util.List;

/**
 * 20261107-chenweihua
 * 目标回复仓储（领域层端口）。
 */
public interface FeOkrObjectiveReplyRepository {

    /** 按主键查（只查未删除） */
    FeOkrObjectiveReply selectById(Long id);

    /** 某目标的全部回复（按时间倒序） */
    List<FeOkrObjectiveReply> selectByObjectiveId(Long objectiveId);

    /** 新增，返回主键 */
    Long insert(FeOkrObjectiveReply reply);

    /** 逻辑删除单条回复 */
    int deleteById(Long id);

    /** 逻辑删除某目标的全部回复（目标删除时级联） */
    int deleteByObjectiveId(Long objectiveId);
}
