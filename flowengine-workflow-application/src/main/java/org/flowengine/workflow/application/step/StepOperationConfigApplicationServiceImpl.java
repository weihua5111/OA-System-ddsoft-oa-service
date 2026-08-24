package org.flowengine.workflow.application.step;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.ButtonConfigItemDTO;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.step.dto.StepOperationConfigSaveRequest;
import org.flowengine.workflow.domain.step.StepOperationConfigPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepOperationConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import cn.hutool.core.bean.BeanUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 步骤操作配置应用服务实现
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class StepOperationConfigApplicationServiceImpl {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepOperationConfigApplicationServiceImpl.class);

    private final StepOperationConfigMapper stepOperationConfigMapper;
    private final ObjectMapper objectMapper;

    public StepOperationConfigDTO getConfig(String definitionId, String stepId) {
        log.info("查询步骤操作配置: definitionId={}, stepId={}", definitionId, stepId);

        if (!StringUtils.hasText(definitionId)) {
            log.warn("definitionId不能为空");
            return new StepOperationConfigDTO();
        }

        List<StepOperationConfigPO> configList;
        if (StringUtils.hasText(stepId)) {
            configList = stepOperationConfigMapper.selectByDefinitionIdAndStepId(definitionId, stepId);
        } else {
            configList = stepOperationConfigMapper.selectByDefinitionId(definitionId);
        }

        return convertToDTO(configList);
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveConfig(StepOperationConfigSaveRequest request) {
        log.info("保存步骤操作配置: definitionId={}, stepId={}",
                request.getDefinitionId(), request.getStepId());

        if (!StringUtils.hasText(request.getDefinitionId())) {
            throw new IllegalArgumentException("流程定义ID不能为空");
        }

        if (StringUtils.hasText(request.getStepId())) {
            stepOperationConfigMapper.deleteByDefinitionIdAndStepId(
                    request.getDefinitionId(), request.getStepId());
        }

        if (request.getConfig() == null || request.getConfig().getButtonConfig() == null
                || request.getConfig().getButtonConfig().isEmpty()) {
            log.info("没有需要保存的操作配置");
            return;
        }

        List<StepOperationConfigPO> configList = convertToPOList(request);
        if (!configList.isEmpty()) {
            stepOperationConfigMapper.batchInsert(configList);
            log.info("成功保存{}条操作配置", configList.size());
        }
    }

    public List<StepOperationConfigPO> listByStepId(String stepId) {
        log.info("查询步骤下的所有操作配置: stepId={}", stepId);

        if (!StringUtils.hasText(stepId)) {
            log.warn("stepId不能为空");
            return List.of();
        }

        return stepOperationConfigMapper.selectByStepId(stepId);
    }

    public List<StepOperationConfigPO> getEnabledOperations(String stepId) {
        log.info("获取启用的操作列表: stepId={}", stepId);

        if (!StringUtils.hasText(stepId)) {
            log.warn("stepId不能为空");
            return List.of();
        }

        return stepOperationConfigMapper.selectEnabledByStepId(stepId);
    }

    private StepOperationConfigDTO convertToDTO(List<StepOperationConfigPO> configList) {
        StepOperationConfigDTO dto = new StepOperationConfigDTO();

        if (configList == null || configList.isEmpty()) {
            return dto;
        }

        List<ButtonConfigItemDTO> buttonConfig = new ArrayList<>();

        for (StepOperationConfigPO po : configList) {
            ButtonConfigItemDTO item = BeanUtil.toBean(po, ButtonConfigItemDTO.class);
            if (item == null) {
                item = new ButtonConfigItemDTO();
                item.setDetailShow(po.getIsEnabled() != null && po.getIsEnabled() == 1);
                item.setButton(po.getOperationName());
                item.setEvent(po.getOperationType());
                item.setValue(po.getPermissionValue());
            }

            try {
                if (StringUtils.hasText(po.getConfigParams())) {
                    var params = objectMapper.readTree(po.getConfigParams());
                    item.setFlowName(params.has("flowName") ? params.get("flowName").asText() : null);
                }
            } catch (Exception e) {
                log.warn("解析操作配置参数失败: {}", e.getMessage());
            }

            buttonConfig.add(item);
        }

        dto.setButtonConfig(buttonConfig);
        return dto;
    }

    private List<StepOperationConfigPO> convertToPOList(StepOperationConfigSaveRequest request) {
        List<StepOperationConfigPO> configList = new ArrayList<>();

        var buttonConfigs = request.getConfig().getButtonConfig();
        for (int i = 0; i < buttonConfigs.size(); i++) {
            var buttonConfig = buttonConfigs.get(i);
            StepOperationConfigPO po = new StepOperationConfigPO();
            po.setConfigId(generateId());
            po.setDefinitionId(request.getDefinitionId());
            po.setStepId(request.getStepId());
            po.setOperationCode(buttonConfig.getEvent());
            po.setOperationName(buttonConfig.getButton());
            po.setIsEnabled(buttonConfig.getDetailShow() != null && buttonConfig.getDetailShow() ? 1 : 0);

            String operationType = mapEventToOperationType(buttonConfig.getEvent());
            po.setOperationType(operationType);
            po.setPermissionType("ALL");
            po.setPermissionValue(buttonConfig.getValue());
            po.setSortOrder(i + 1);

            try {
                var paramsNode = objectMapper.createObjectNode();
                paramsNode.put("flowName", buttonConfig.getFlowName());
                paramsNode.put("value", buttonConfig.getValue());
                po.setConfigParams(objectMapper.writeValueAsString(paramsNode));
            } catch (Exception e) {
                log.warn("序列化操作配置参数失败: {}", e.getMessage());
                po.setConfigParams("{}");
            }

            po.setDelFlag(0);
            po.setCreateTime(LocalDateTime.now());
            po.setCreateBy("system");

            configList.add(po);
        }

        return configList;
    }

    private String mapEventToOperationType(String event) {
        if (event == null) {
            return "CUSTOM";
        }
        return switch (event.toUpperCase()) {
            case "COMPLETE" -> "COMPLETE";
            case "REJECT" -> "REJECT";
            case "REJECT_TO_STEP" -> "REJECT_TO_STEP";
            case "WITHDRAW" -> "WITHDRAW";
            case "DELEGATE" -> "DELEGATE";
            case "TRANSFER" -> "TRANSFER";
            case "ADD_SIGN" -> "ADD_SIGN";
            case "REMOVE_SIGN" -> "REMOVE_SIGN";
            case "FORWARD" -> "FORWARD";
            case "CC" -> "CC";
            case "URGENT" -> "URGENT";
            case "PRINT" -> "PRINT";
            default -> "CUSTOM";
        };
    }

    private Long generateId() {
        return System.currentTimeMillis() * 1000 + (long) (Math.random() * 1000);
    }
}
