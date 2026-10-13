package org.flowengine.workflow.application.definition;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.mybatis.utils.IdGeneratorUtil;
import org.flowengine.workflow.application.step.dto.FormFieldAttriLinkDTO;
import org.flowengine.workflow.application.step.dto.FormFieldAttriLinkSaveRequest;
import org.flowengine.workflow.domain.model.definition.FormFieldAttriLink;
import org.flowengine.workflow.domain.repository.FormFieldAttriLinkRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 表单字段属性链接应用服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class FormFieldAttriLinkApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormFieldAttriLinkApplicationService.class);

    private final FormFieldAttriLinkRepository formFieldAttriLinkRepository;

    /**
     * 获取表单字段属性链接列表
     *
     * @param definitionId 流程定义ID
     * @return 表单字段属性链接DTO列表
     */
    public List<FormFieldAttriLinkDTO> getFormFieldAttriLinkList(String definitionId) {
        if (!StringUtils.hasText(definitionId)) {
            log.warn("获取表单字段属性链接失败: definitionId为空");
            return List.of();
        }
        log.info("查询表单字段属性链接配置: definitionId={}", definitionId);
        List<FormFieldAttriLink> list = formFieldAttriLinkRepository.findByDefinitionId(definitionId);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 根据步骤ID获取表单字段属性链接列表
     *
     * @param stepId 步骤ID
     * @return 表单字段属性链接DTO列表
     */
    public List<FormFieldAttriLinkDTO> listByStepId(Long stepId) {
        if (stepId == null) {
            log.warn("获取表单字段属性链接失败: stepId为空");
            return List.of();
        }
        log.info("查询表单字段属性链接配置: stepId={}", stepId);
        List<FormFieldAttriLink> list = formFieldAttriLinkRepository.findByStepId(stepId);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 根据表单ID获取表单字段属性链接列表
     *
     * @param formId 表单ID
     * @return 表单字段属性链接DTO列表
     */
    public List<FormFieldAttriLinkDTO> listByFormId(String formId) {
        if (!StringUtils.hasText(formId)) {
            log.warn("获取表单字段属性链接失败: formId为空");
            return List.of();
        }
        log.info("查询表单字段属性链接配置: formId={}", formId);
        List<FormFieldAttriLink> list = formFieldAttriLinkRepository.findByFormId(formId);
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 保存表单字段属性链接配置
     *
     * @param request 保存请求
     * @param userId  用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveFormFieldAttriLink(FormFieldAttriLinkSaveRequest request, Long userId) {
        if (request == null || !StringUtils.hasText(request.getDefinitionId())) {
            log.warn("保存表单字段属性链接失败: 请求参数无效");
            return;
        }
        log.info("保存表单字段属性链接配置: definitionId={}, userId={}",
                request.getDefinitionId(), userId);

        String userName = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();

        // 先删除旧数据（逻辑删除）
        int deletedCount = formFieldAttriLinkRepository.deleteByDefinitionId(request.getDefinitionId());
        log.info("删除旧数据: {}条", deletedCount);

        // 插入新数据
        if (request.getLinks() != null && !request.getLinks().isEmpty()) {
            List<FormFieldAttriLink> poList = request.getLinks().stream()
                    .map(dto -> convertToDomain(dto, request, userName, now))
                    .collect(Collectors.toList());
            formFieldAttriLinkRepository.batchInsert(poList);
            log.info("插入新数据: {}条", poList.size());
        }
    }

    /**
     * 根据流程定义ID删除表单字段属性链接
     *
     * @param definitionId 流程定义ID
     * @return 删除数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteByDefinitionId(String definitionId) {
        if (!StringUtils.hasText(definitionId)) {
            log.warn("删除表单字段属性链接失败: definitionId为空");
            return 0;
        }
        log.info("删除表单字段属性链接配置: definitionId={}", definitionId);
        return formFieldAttriLinkRepository.deleteByDefinitionId(definitionId);
    }

    /**
     * 领域模型转DTO
     */
    private FormFieldAttriLinkDTO convertToDTO(FormFieldAttriLink po) {
        if (po == null) {
            return null;
        }
        FormFieldAttriLinkDTO dto = new FormFieldAttriLinkDTO();
        dto.setLinkId(po.getLinkId());
        dto.setDefinitionId(po.getDefinitionId());
        dto.setStepId(po.getStepId());
        dto.setProcId(po.getProcId());
        dto.setFormId(po.getFormId());
        dto.setFieldName(po.getFieldName());
        dto.setFieldLabel(po.getFieldLabel());
        dto.setFieldType(po.getFieldType());
        dto.setAttributeName(po.getAttributeName());
        dto.setAttributeValue(po.getAttributeValue());
        dto.setLinkType(po.getLinkType());
        dto.setLinkExpression(po.getLinkExpression());
        dto.setVisible(po.getIsVisible() != null && po.getIsVisible() == 1);
        dto.setEditable(po.getIsEditable() != null && po.getIsEditable() == 1);
        dto.setRequired(po.getIsRequired() != null && po.getIsRequired() == 1);
        dto.setValidationRule(po.getValidationRule());
        dto.setDefaultValue(po.getDefaultValue());
        dto.setPlaceholder(po.getPlaceholder());
        dto.setTooltip(po.getTooltip());
        dto.setRemark(po.getRemark());
        return dto;
    }

    /**
     * DTO转领域模型
     */
    private FormFieldAttriLink convertToDomain(FormFieldAttriLinkDTO dto,
                                               FormFieldAttriLinkSaveRequest request,
                                               String userName,
                                               LocalDateTime now) {
        FormFieldAttriLink po = new FormFieldAttriLink();
        po.setDefinitionId(request.getDefinitionId());
        po.setStepId(request.getStepId() != null ? request.getStepId() : dto.getStepId());
        po.setProcId(request.getFormId() != null ? request.getFormId() : dto.getProcId());
        po.setFormId(dto.getFormId() != null ? dto.getFormId() : request.getFormId());
        po.setFieldName(dto.getFieldName());
        po.setFieldLabel(dto.getFieldLabel());
        po.setFieldType(dto.getFieldType());
        po.setAttributeName(dto.getAttributeName());
        po.setAttributeValue(dto.getAttributeValue());
        po.setLinkType(dto.getLinkType());
        po.setLinkExpression(dto.getLinkExpression());
        po.setIsVisible(dto.getVisible() != null && dto.getVisible() ? 1 : 0);
        po.setIsEditable(dto.getEditable() != null && dto.getEditable() ? 1 : 0);
        po.setIsRequired(dto.getRequired() != null && dto.getRequired() ? 1 : 0);
        po.setValidationRule(dto.getValidationRule());
        po.setDefaultValue(dto.getDefaultValue());
        po.setPlaceholder(dto.getPlaceholder());
        po.setTooltip(dto.getTooltip());
        po.setCreateBy(userName);
        po.setCreateTime(now);
        po.setUpdateBy(userName);
        po.setUpdateTime(now);
        po.setDelFlag(0);
        po.setRemark(dto.getRemark());
        return po;
    }
}
