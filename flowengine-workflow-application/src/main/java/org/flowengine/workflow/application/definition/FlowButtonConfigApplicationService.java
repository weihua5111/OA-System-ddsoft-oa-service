package org.flowengine.workflow.application.definition;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.CustomButtonDTO;
import org.flowengine.workflow.application.step.dto.FlowButtonConfigDTO;
import org.flowengine.workflow.application.step.dto.FlowButtonConfigSaveRequest;
import org.flowengine.workflow.application.step.dto.NormalButtonDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowButtonConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowButtonConfigPO;
import org.flowengine.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Flow button config application service
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class FlowButtonConfigApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowButtonConfigApplicationService.class);

    private final FlowButtonConfigMapper flowButtonConfigMapper;
    private final ObjectMapper objectMapper;

    /**
     * Get flow button config list
     *
     * @param definitionId flow definition ID
     * @return button config list
     */
    public List<FlowButtonConfigDTO> getButtonConfig(String definitionId) {
        log.info("Query flow button config list: definitionId={}", definitionId);
        List<FlowButtonConfigPO> poList = flowButtonConfigMapper.selectByDefinitionId(definitionId);
        return poList.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get single flow button config
     *
     * @param definitionId flow definition ID
     * @return button config
     */
    public FlowButtonConfigDTO getButtonConfigOne(String definitionId) {
        log.info("Query single flow button config: definitionId={}", definitionId);
        FlowButtonConfigPO po = flowButtonConfigMapper.selectOneByDefinitionId(definitionId);
        return convertToDTO(po);
    }

    /**
     * Save flow button config
     *
     * @param request save request
     * @param userId  user ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveButtonConfig(FlowButtonConfigSaveRequest request, Long userId) {
        log.info("Save flow button config: definitionId={}, userId={}", request.getDefinitionId(), userId);
        FlowButtonConfigPO existingPO = flowButtonConfigMapper.selectOneByDefinitionId(request.getDefinitionId());
        FlowButtonConfigPO po = new FlowButtonConfigPO();
        po.setDefinitionId(request.getDefinitionId());
        try {
            po.setConfig(request.getConfig() != null ? objectMapper.writeValueAsString(request.getConfig()) : null);
        } catch (Exception e) {
            log.error("Serialize button config failed", e);
            throw new ButtonConfigBusinessException("Serialize button config failed");
        }

        if (existingPO != null) {
            po.setId(existingPO.getId());
            po.setUpdateBy(String.valueOf(userId));
            po.setUpdateTime(LocalDateTime.now());
            flowButtonConfigMapper.updateById(po);
            log.info("Update button config successfully: id={}", existingPO.getId());
        } else {
            po.setCreateBy(String.valueOf(userId));
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateBy(String.valueOf(userId));
            po.setUpdateTime(LocalDateTime.now());
            po.setDelFlag(0);
            flowButtonConfigMapper.insert(po);
            log.info("Create button config successfully: id={}", po.getId());
        }
    }

    /**
     * Delete button config by button ID
     *
     * @param buttonId button ID
     * @param userId   user ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteButtonConfig(Long buttonId, Long userId) {
        log.info("Delete button config: buttonId={}, userId={}", buttonId, userId);
        FlowButtonConfigPO po = flowButtonConfigMapper.selectByButtonId(buttonId);
        if (po != null) {
            po.setDelFlag(1);
            po.setUpdateBy(String.valueOf(userId));
            po.setUpdateTime(LocalDateTime.now());
            flowButtonConfigMapper.updateById(po);
            log.info("Logical delete button config successfully: id={}", po.getId());
        } else {
            log.warn("Button config not found: buttonId={}", buttonId);
        }
    }

    /**
     * Delete all button configs by flow definition ID
     *
     * @param definitionId flow definition ID
     * @param userId       user ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllByDefinitionId(String definitionId, Long userId) {
        log.info("Delete all button configs under flow definition: definitionId={}, userId={}", definitionId, userId);
        int count = flowButtonConfigMapper.deleteByDefinitionId(definitionId, String.valueOf(userId));
        log.info("Batch delete button configs successfully: count={}", count);
    }

    /**
     * Query button list by step ID
     *
     * @param stepId step ID
     * @return button config list
     */
    public List<FlowButtonConfigDTO> listByStepId(Long stepId) {
        log.info("Query button list by step ID: stepId={}", stepId);
        List<FlowButtonConfigPO> poList = flowButtonConfigMapper.selectByStepId(stepId);
        return poList.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Query button config by process instance ID
     *
     * @param procId process instance ID
     * @return button config list
     */
    public List<FlowButtonConfigDTO> listByProcId(String procId) {
        log.info("Query button config by process instance ID: procId={}", procId);
        List<FlowButtonConfigPO> poList = flowButtonConfigMapper.selectByProcId(procId);
        return poList.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Get visible button configs
     *
     * @param definitionId flow definition ID
     * @return visible button config list
     */
    public List<FlowButtonConfigDTO> listVisibleButtons(String definitionId) {
        log.info("Get visible button configs: definitionId={}", definitionId);
        List<FlowButtonConfigPO> poList = flowButtonConfigMapper.selectVisibleByDefinitionId(definitionId);
        return poList.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Count buttons
     *
     * @param definitionId flow definition ID
     * @return button count
     */
    public int countButtons(String definitionId) {
        return flowButtonConfigMapper.countByDefinitionId(definitionId);
    }

    /**
     * PO to DTO
     */
    private FlowButtonConfigDTO convertToDTO(FlowButtonConfigPO po) {
        if (po == null) {
            return null;
        }
        FlowButtonConfigDTO dto = new FlowButtonConfigDTO();
        dto.setId(po.getId());
        dto.setDefinitionId(po.getDefinitionId());
        if (po.getConfig() != null) {
            try {
                // Set raw JSON string first
                dto.setConfig(po.getConfig());
                // Then parse button config properties from JSON
                ButtonConfigJson configJson = objectMapper.readValue(po.getConfig(), ButtonConfigJson.class);
                dto.setStartFlowAppButton(configJson.getStartFlowAppButton());
                dto.setHideInTodo(configJson.getHideInTodo());
                dto.setNormalButtons(configJson.getNormalButtons() != null
                    ? configJson.getNormalButtons().stream().map(nbj -> {
                        NormalButtonDTO btnDto = new NormalButtonDTO();
                        btnDto.setKey(nbj.getKey());
                        btnDto.setValue(Boolean.valueOf(nbj.getValue()));
                        btnDto.setLabel(nbj.getLabel());
                        btnDto.setType(nbj.getType());
                        return btnDto;
                    }).collect(Collectors.toList())
                    : null);
                dto.setCustomButtons(configJson.getCustomButtons() != null
                    ? configJson.getCustomButtons().stream().map(cbj -> {
                        CustomButtonDTO btnDto = new CustomButtonDTO();
                        btnDto.setKey(cbj.getKey());
                        btnDto.setLabel(cbj.getLabel());
                        btnDto.setType(cbj.getType());
                        btnDto.setColor(cbj.getColor());
                        btnDto.setIcon(cbj.getIcon());
                        btnDto.setPermission(cbj.getPermission());
                        btnDto.setEnabled(cbj.getEnabled());
                        btnDto.setClickEvent(cbj.getClickEvent());
                        btnDto.setConfirmText(cbj.getConfirmText());
                        btnDto.setSort(cbj.getSort());
                        return btnDto;
                    }).collect(Collectors.toList())
                    : null);
                dto.setHeadPosition(configJson.getHeadPosition());
                dto.setUpAndDownSpacing(configJson.getUpAndDownSpacing());
                dto.setOriginalAngle(configJson.getOriginalAngle());
            } catch (Exception e) {
                log.warn("Parse button config JSON failed: {}", po.getConfig(), e);
            }
        }
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            dto.setUpdateTime(po.getUpdateTime().toString());
        }
        return dto;
    }

    private static class ButtonConfigJson {
        private Boolean startFlowAppButton;
        private Boolean hideInTodo;
        private List<NormalButtonJson> normalButtons;
        private List<CustomButtonJson> customButtons;
        private String headPosition;
        private String upAndDownSpacing;
        private String originalAngle;

        public Boolean getStartFlowAppButton() { return startFlowAppButton; }
        public void setStartFlowAppButton(Boolean startFlowAppButton) { this.startFlowAppButton = startFlowAppButton; }
        public Boolean getHideInTodo() { return hideInTodo; }
        public void setHideInTodo(Boolean hideInTodo) { this.hideInTodo = hideInTodo; }
        public List<NormalButtonJson> getNormalButtons() { return normalButtons; }
        public void setNormalButtons(List<NormalButtonJson> normalButtons) { this.normalButtons = normalButtons; }
        public List<CustomButtonJson> getCustomButtons() { return customButtons; }
        public void setCustomButtons(List<CustomButtonJson> customButtons) { this.customButtons = customButtons; }
        public String getHeadPosition() { return headPosition; }
        public void setHeadPosition(String headPosition) { this.headPosition = headPosition; }
        public String getUpAndDownSpacing() { return upAndDownSpacing; }
        public void setUpAndDownSpacing(String upAndDownSpacing) { this.upAndDownSpacing = upAndDownSpacing; }
        public String getOriginalAngle() { return originalAngle; }
        public void setOriginalAngle(String originalAngle) { this.originalAngle = originalAngle; }
    }

    private static class NormalButtonJson {
        private String key;
        private String value;
        private String label;
        private String type;

        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        public String getValue() { return value; }
        public void setValue(String value) { this.value = value; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
    }

    private static class CustomButtonJson {
        private String key;
        private String label;
        private String type;
        private String color;
        private String icon;
        private String permission;
        private Boolean enabled;
        private String clickEvent;
        private String confirmText;
        private Integer sort;

        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
        public String getIcon() { return icon; }
        public void setIcon(String icon) { this.icon = icon; }
        public String getPermission() { return permission; }
        public void setPermission(String permission) { this.permission = permission; }
        public Boolean getEnabled() { return enabled; }
        public void setEnabled(Boolean enabled) { this.enabled = enabled; }
        public String getClickEvent() { return clickEvent; }
        public void setClickEvent(String clickEvent) { this.clickEvent = clickEvent; }
        public String getConfirmText() { return confirmText; }
        public void setConfirmText(String confirmText) { this.confirmText = confirmText; }
        public Integer getSort() { return sort; }
        public void setSort(Integer sort) { this.sort = sort; }
    }

    private static class ButtonConfigBusinessException extends RuntimeException {
        public ButtonConfigBusinessException(String message) {
            super(message);
        }
    }
}
