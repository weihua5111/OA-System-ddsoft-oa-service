package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.FormFieldAttriLink;
import org.flowengine.workflow.domain.repository.FormFieldAttriLinkRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FormFieldAttriLinkMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormFieldAttriLinkPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 表单字段属性链接仓储适配器实现（DDD Infrastructure 层）
 * 通过 FormFieldAttriLinkMapper 操作 fe_wf_form_field_link 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code AND del_flag = 0} 等全部留在 Mapper 里，避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 批量插入保持「整列表一次交给 Mapper 的 {@code <foreach>}」的原有行为，不在此处分片。
 * <p>
 * 刻意不加 {@code @Primary}：本仓存在 CQRS 多实现并存的历史设计，端口注入靠类型消歧，
 * 不在适配器层替上游做选择。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class FormFieldAttriLinkRepositoryAdapter implements FormFieldAttriLinkRepository {

    private final FormFieldAttriLinkMapper formFieldAttriLinkMapper;

    @Override
    public int batchInsert(List<FormFieldAttriLink> list) {
        // 20261013-A0-2 主键是 linkId，整批一次性交给 Mapper 生成多值 INSERT
        return formFieldAttriLinkMapper.batchInsert(convertToPOList(list));
    }

    @Override
    public List<FormFieldAttriLink> findByDefinitionId(String definitionId) {
        return convertToDomainList(formFieldAttriLinkMapper.selectByDefinitionId(definitionId));
    }

    @Override
    public List<FormFieldAttriLink> findByFormId(String formId) {
        return convertToDomainList(formFieldAttriLinkMapper.selectByFormId(formId));
    }

    @Override
    public List<FormFieldAttriLink> findByStepId(Long stepId) {
        return convertToDomainList(formFieldAttriLinkMapper.selectByStepId(stepId));
    }

    @Override
    public int deleteByDefinitionId(String definitionId) {
        return formFieldAttriLinkMapper.deleteByDefinitionId(definitionId);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private FormFieldAttriLink convertToDomain(FormFieldAttriLinkPO po) {
        if (po == null) {
            return null;
        }
        return FormFieldAttriLink.builder()
                .linkId(po.getLinkId())
                .definitionId(po.getDefinitionId())
                .stepId(po.getStepId())
                .procId(po.getProcId())
                .formId(po.getFormId())
                .fieldName(po.getFieldName())
                .fieldLabel(po.getFieldLabel())
                .fieldType(po.getFieldType())
                .attributeName(po.getAttributeName())
                .attributeValue(po.getAttributeValue())
                .linkType(po.getLinkType())
                .linkExpression(po.getLinkExpression())
                .isVisible(po.getIsVisible())
                .isEditable(po.getIsEditable())
                .isRequired(po.getIsRequired())
                .validationRule(po.getValidationRule())
                .defaultValue(po.getDefaultValue())
                .placeholder(po.getPlaceholder())
                .tooltip(po.getTooltip())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .remark(po.getRemark())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private FormFieldAttriLinkPO convertToPO(FormFieldAttriLink link) {
        if (link == null) {
            return null;
        }
        FormFieldAttriLinkPO po = new FormFieldAttriLinkPO();
        po.setLinkId(link.getLinkId());
        po.setDefinitionId(link.getDefinitionId());
        po.setStepId(link.getStepId());
        po.setProcId(link.getProcId());
        po.setFormId(link.getFormId());
        po.setFieldName(link.getFieldName());
        po.setFieldLabel(link.getFieldLabel());
        po.setFieldType(link.getFieldType());
        po.setAttributeName(link.getAttributeName());
        po.setAttributeValue(link.getAttributeValue());
        po.setLinkType(link.getLinkType());
        po.setLinkExpression(link.getLinkExpression());
        po.setIsVisible(link.getIsVisible());
        po.setIsEditable(link.getIsEditable());
        po.setIsRequired(link.getIsRequired());
        po.setValidationRule(link.getValidationRule());
        po.setDefaultValue(link.getDefaultValue());
        po.setPlaceholder(link.getPlaceholder());
        po.setTooltip(link.getTooltip());
        po.setCreateBy(link.getCreateBy());
        po.setCreateTime(link.getCreateTime());
        po.setUpdateBy(link.getUpdateBy());
        po.setUpdateTime(link.getUpdateTime());
        po.setDelFlag(link.getDelFlag());
        po.setRemark(link.getRemark());
        return po;
    }

    private List<FormFieldAttriLinkPO> convertToPOList(List<FormFieldAttriLink> list) {
        if (list == null) {
            return List.of();
        }
        return list.stream()
                .map(this::convertToPO)
                .collect(Collectors.toList());
    }

    private List<FormFieldAttriLink> convertToDomainList(List<FormFieldAttriLinkPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
