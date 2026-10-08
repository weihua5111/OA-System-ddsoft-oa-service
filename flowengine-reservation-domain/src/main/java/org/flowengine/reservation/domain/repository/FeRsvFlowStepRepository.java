package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvFlowStep;

import java.util.List;

/**
 * 流程步骤仓储。
 * 20261007-chenweihua：步骤是模板的子文档，按模板整读整写（全量替换），
 * 因此只暴露 listByTemplateId / deleteByTemplateId / insert / deleteById，
 * 不提供单步 update——改一个步骤 = 重存整组，避免局部更新带来的排序错乱。
 */
public interface FeRsvFlowStepRepository {

    /**
     * 按模板列出全部步骤。
     *
     * @param templateId 模板主键
     * @return 步骤列表，按 step_no 升序
     */
    List<FeRsvFlowStep> listByTemplateId(Long templateId);

    /**
     * 新增步骤。
     *
     * @param step 步骤实体
     * @return 影响行数
     */
    int insert(FeRsvFlowStep step);

    /**
     * 按模板物理删除全部步骤（模板删除/全量替换步骤组时调用）。
     *
     * @param templateId 模板主键
     * @return 影响行数
     */
    int deleteByTemplateId(Long templateId);

    /**
     * 按主键物理删除步骤。
     *
     * @param id 步骤主键
     * @return 影响行数
     */
    int deleteById(Long id);
}