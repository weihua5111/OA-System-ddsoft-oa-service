package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FormFieldAttriLink;

import java.util.List;

/**
 * 表单字段属性链接仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_form_field_link 表的读写操作，应用层通过此接口访问字段属性链接，不直接依赖 Mapper/PO。
 * <p>
 * 删除可见性（{@code del_flag = 0}）完全由 infrastructure 侧决定，端口不再重复表达。
 * <p>
 * 注意：本表主键为 {@code linkId}（无 {@code id} 字段），故按主键定位的方法名均带 linkId 前缀。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface FormFieldAttriLinkRepository {

    /**
     * 批量插入字段属性链接（对应 Mapper 的 batchInsert）
     * <p>
     * 一次性交由 Mapper 的 {@code <foreach>} 生成多值 INSERT，不在端口层做分片，
     * 也不改变调用方「先删后插」的既有批处理顺序。
     *
     * @param list 待插入的字段属性链接列表（linkId 为本表主键）
     * @return 影响行数
     */
    int batchInsert(List<FormFieldAttriLink> list);

    /**
     * 根据流程定义ID查询字段属性链接列表
     *
     * @param definitionId 流程定义ID
     * @return 字段属性链接列表
     */
    List<FormFieldAttriLink> findByDefinitionId(String definitionId);

    /**
     * 根据表单ID查询字段属性链接列表
     *
     * @param formId 表单ID
     * @return 字段属性链接列表
     */
    List<FormFieldAttriLink> findByFormId(String formId);

    /**
     * 根据步骤ID查询字段属性链接列表
     *
     * @param stepId 步骤ID
     * @return 字段属性链接列表
     */
    List<FormFieldAttriLink> findByStepId(Long stepId);

    /**
     * 根据流程定义ID逻辑删除字段属性链接
     *
     * @param definitionId 流程定义ID
     * @return 影响行数
     */
    int deleteByDefinitionId(String definitionId);
}
