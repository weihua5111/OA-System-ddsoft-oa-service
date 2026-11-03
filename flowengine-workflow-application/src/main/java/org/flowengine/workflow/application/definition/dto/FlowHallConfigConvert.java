package org.flowengine.workflow.application.definition.dto;

import org.flowengine.workflow.domain.model.definition.FlowHallConfig;

/**
 * 使用帮助配置 DTO 与领域聚合的互转。
 *
 * 依赖：FlowHallConfig
 * 被依赖：FlowHallConfigApplicationService
 * 约束：纯字段搬运，不允许出现任何业务判断 —— 校验在 FlowHallConfig.validateForSave()
 *
 * 20261104-chenweihua
 *
 * 两侧字段同名同类型，逐字段写出来而不是用反射拷贝：
 * 反射拷贝在字段改名时不会报错、只会静默丢值，而这份配置一旦丢字段就是用户数据丢失。
 */
public final class FlowHallConfigConvert {

    private FlowHallConfigConvert() {
    }

    /** 聚合 → 出参；审计字段与主键不参与，前端只按 definitionId 定位 */
    public static FlowHallConfigDTO toDTO(FlowHallConfig config) {
        FlowHallConfigDTO dto = new FlowHallConfigDTO();
        dto.setDefinitionId(config.getDefinitionId());
        dto.setTitle(config.getTitle());
        dto.setTags(config.getTags());
        dto.setMetaFields(config.getMetaFields());
        dto.setScore(config.getScore());
        dto.setScoreLabel(config.getScoreLabel());
        dto.setTabs(config.getTabs());
        dto.setBasicInfo(config.getBasicInfo());
        dto.setProcessSteps(config.getProcessSteps());
        dto.setMaterialsTitle(config.getMaterialsTitle());
        dto.setMaterialHeaders(config.getMaterialHeaders());
        dto.setMaterials(config.getMaterials());
        dto.setConditionsTitle(config.getConditionsTitle());
        dto.setConditionsEnabled(config.getConditionsEnabled());
        dto.setConditions(config.getConditions());
        dto.setFeeTitle(config.getFeeTitle());
        dto.setFees(config.getFees());
        dto.setBasisTitle(config.getBasisTitle());
        dto.setBasisRows(config.getBasisRows());
        dto.setLocationTitle(config.getLocationTitle());
        dto.setLocations(config.getLocations());
        dto.setFaqs(config.getFaqs());
        dto.setFooterButtons(config.getFooterButtons());
        dto.setConsultUserId(config.getConsultUserId());
        dto.setConsultUserName(config.getConsultUserName());
        return dto;
    }

    /** 入参 → 聚合；主键与审计字段留空，由应用层按「新增还是覆盖」补齐 */
    public static FlowHallConfig toEntity(FlowHallConfigDTO dto) {
        return FlowHallConfig.builder()
                .definitionId(dto.getDefinitionId())
                .title(dto.getTitle())
                .tags(dto.getTags())
                .metaFields(dto.getMetaFields())
                .score(dto.getScore())
                .scoreLabel(dto.getScoreLabel())
                .tabs(dto.getTabs())
                .basicInfo(dto.getBasicInfo())
                .processSteps(dto.getProcessSteps())
                .materialsTitle(dto.getMaterialsTitle())
                .materialHeaders(dto.getMaterialHeaders())
                .materials(dto.getMaterials())
                .conditionsTitle(dto.getConditionsTitle())
                .conditionsEnabled(dto.getConditionsEnabled())
                .conditions(dto.getConditions())
                .feeTitle(dto.getFeeTitle())
                .fees(dto.getFees())
                .basisTitle(dto.getBasisTitle())
                .basisRows(dto.getBasisRows())
                .locationTitle(dto.getLocationTitle())
                .locations(dto.getLocations())
                .faqs(dto.getFaqs())
                .footerButtons(dto.getFooterButtons())
                .consultUserId(dto.getConsultUserId())
                .consultUserName(dto.getConsultUserName())
                .build();
    }
}
