package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.model.definition.FlowHallConfig;
import org.flowengine.workflow.domain.repository.FlowHallConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowHallConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowHallConfigPO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 流程「使用帮助」配置仓储适配器：领域聚合与 fe_wf_hall_config 行之间的翻译。
 *
 * 依赖：FlowHallConfigMapper、FlowHallConfigPO、ObjectMapper
 * 被依赖：FlowHallConfigApplicationService（只经 FlowHallConfigRepository 接口）
 * 约束：JSON 编解码只允许出现在这一层 —— application.definition 包受 ArchUnit R4 门禁，不得引用 infrastructure
 *
 * 20261104-chenweihua
 *
 * 写库前把 null 归一为 ''/0/[]/{} ：表的业务列全部 NOT NULL，
 * 而 MyBatis-Plus 默认字段策略会整列省略 null 值 —— 不归一的话
 * 「用户清空咨询人／删光标签」这类写回会静默失效，库里留着旧值。
 * 归一之后参与写入的值永不为 null，既不必给列开 updateStrategy=ALWAYS，
 * 也不必担心 jsonb 的 TypeHandler 收到 null 时因缺 jdbcType 而抛异常。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FlowHallConfigRepositoryAdapter implements FlowHallConfigRepository {

    /** 数组型 jsonb 列的落库空值 */
    private static final String EMPTY_ARRAY = "[]";

    /** 对象型 jsonb 列的落库空值 */
    private static final String EMPTY_OBJECT = "{}";

    /** 泛型擦除后 Jackson 要靠 TypeReference 保留形参类型，用常量复用，避免每次读取现场构造匿名类 */
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private static final TypeReference<List<Map<String, Object>>> OBJECT_LIST = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, Object>> OBJECT_MAP = new TypeReference<>() {
    };

    private final FlowHallConfigMapper flowHallConfigMapper;

    private final ObjectMapper objectMapper;

    @Override
    public Optional<FlowHallConfig> findByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return Optional.empty();
        }
        // 部分唯一索引 (tenant_id, definition_id) WHERE del_flag = 0 保证最多命中一行，
        // 租户条件与 del_flag 条件均由 MyBatis 拦截器自动追加
        FlowHallConfigPO po = flowHallConfigMapper.selectOne(
                new LambdaQueryWrapper<FlowHallConfigPO>().eq(FlowHallConfigPO::getDefinitionId, definitionId));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public FlowHallConfig save(FlowHallConfig config) {
        FlowHallConfigPO po = toPO(config);
        flowHallConfigMapper.insert(po);
        // insert 后雪花主键回填在 PO 上，带回聚合，调用方拿到的是完整实体
        config.setId(po.getId());
        return config;
    }

    @Override
    public FlowHallConfig update(FlowHallConfig config) {
        flowHallConfigMapper.updateById(toPO(config));
        return config;
    }

    @Override
    public void deleteByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return;
        }
        // PO 上有 @TableLogic，delete 会被改写成 UPDATE del_flag = 1
        flowHallConfigMapper.delete(new LambdaQueryWrapper<FlowHallConfigPO>()
                .eq(FlowHallConfigPO::getDefinitionId, definitionId));
    }

    /** 领域聚合转持久化对象：标量列直接搬，分组列转成 JSON 文本 */
    private FlowHallConfigPO toPO(FlowHallConfig config) {
        FlowHallConfigPO po = new FlowHallConfigPO();
        po.setId(config.getId());
        po.setDefinitionId(config.getDefinitionId());
        po.setTitle(nullToEmpty(config.getTitle()));
        po.setTags(writeJson(config.getTags(), EMPTY_ARRAY));
        po.setMetaFields(writeJson(config.getMetaFields(), EMPTY_ARRAY));
        po.setScore(config.getScore() == null ? BigDecimal.ZERO : config.getScore());
        po.setScoreLabel(nullToEmpty(config.getScoreLabel()));
        po.setTabs(writeJson(config.getTabs(), EMPTY_ARRAY));
        po.setBasicInfo(nullToEmpty(config.getBasicInfo()));
        po.setProcessSteps(writeJson(config.getProcessSteps(), EMPTY_ARRAY));
        po.setMaterialsTitle(nullToEmpty(config.getMaterialsTitle()));
        po.setMaterialHeaders(writeJson(config.getMaterialHeaders(), EMPTY_OBJECT));
        po.setMaterials(writeJson(config.getMaterials(), EMPTY_ARRAY));
        po.setConditionsTitle(nullToEmpty(config.getConditionsTitle()));
        po.setConditionsEnabled(config.getConditionsEnabled() == null || config.getConditionsEnabled());
        po.setConditions(writeJson(config.getConditions(), EMPTY_ARRAY));
        po.setFeeTitle(nullToEmpty(config.getFeeTitle()));
        po.setFees(writeJson(config.getFees(), EMPTY_ARRAY));
        po.setBasisTitle(nullToEmpty(config.getBasisTitle()));
        po.setBasisRows(writeJson(config.getBasisRows(), EMPTY_ARRAY));
        po.setLocationTitle(nullToEmpty(config.getLocationTitle()));
        po.setLocations(writeJson(config.getLocations(), EMPTY_ARRAY));
        po.setFaqs(writeJson(config.getFaqs(), EMPTY_ARRAY));
        po.setFooterButtons(writeJson(config.getFooterButtons(), EMPTY_OBJECT));
        po.setConsultUserId(nullToEmpty(config.getConsultUserId()));
        po.setConsultUserName(nullToEmpty(config.getConsultUserName()));
        po.setDelFlag(config.getDelFlag() == null ? 0 : config.getDelFlag());
        po.setCreateBy(config.getCreateBy());
        po.setCreateTime(config.getCreateTime());
        po.setUpdateBy(config.getUpdateBy());
        po.setUpdateTime(config.getUpdateTime());
        return po;
    }

    /** 持久化对象转领域聚合：库里存成的 JSON 文本还原为集合/Map 交回上层 */
    private FlowHallConfig toDomain(FlowHallConfigPO po) {
        return FlowHallConfig.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .title(po.getTitle())
                .tags(readStringList(po.getTags()))
                .metaFields(readObjectList(po.getMetaFields()))
                .score(po.getScore())
                .scoreLabel(po.getScoreLabel())
                .tabs(readObjectList(po.getTabs()))
                .basicInfo(po.getBasicInfo())
                .processSteps(readObjectList(po.getProcessSteps()))
                .materialsTitle(po.getMaterialsTitle())
                .materialHeaders(readObjectMap(po.getMaterialHeaders()))
                .materials(readObjectList(po.getMaterials()))
                .conditionsTitle(po.getConditionsTitle())
                .conditionsEnabled(po.getConditionsEnabled())
                .conditions(readObjectList(po.getConditions()))
                .feeTitle(po.getFeeTitle())
                .fees(readObjectList(po.getFees()))
                .basisTitle(po.getBasisTitle())
                .basisRows(readObjectList(po.getBasisRows()))
                .locationTitle(po.getLocationTitle())
                .locations(readObjectList(po.getLocations()))
                .faqs(readObjectList(po.getFaqs()))
                .footerButtons(readObjectMap(po.getFooterButtons()))
                .consultUserId(po.getConsultUserId())
                .consultUserName(po.getConsultUserName())
                .delFlag(po.getDelFlag())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .build();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /**
     * 对象转 JSON 文本；空集合与 null 一律落成该列的空值字面量。
     * 宁可写 "[]" 也不写 null —— 见类注释里的 NOT_NULL 归一约束。
     */
    private String writeJson(Object value, String emptyLiteral) {
        if (value == null || (value instanceof Collection<?> items && items.isEmpty())) {
            return emptyLiteral;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            log.error("使用帮助配置序列化失败", e);
            throw new ServiceException("使用帮助配置保存失败：内容中存在无法序列化的结构");
        }
    }

    /**
     * JSON 文本转集合。
     *
     * jsonb 列在建列时已由 PostgreSQL 校验过语法，读出来必然合法，
     * 因此这里只需处理「列值意外为空」这一种情况，回落成空集合而不是抛错，
     * 免得一条手工插入的半成品数据把整个配置页打不开。
     */
    private List<String> readStringList(String json) {
        return isBlank(json) ? List.of() : parse(json, STRING_LIST);
    }

    private List<Map<String, Object>> readObjectList(String json) {
        return isBlank(json) ? List.of() : parse(json, OBJECT_LIST);
    }

    private Map<String, Object> readObjectMap(String json) {
        return isBlank(json) ? Map.of() : parse(json, OBJECT_MAP);
    }

    private static boolean isBlank(String json) {
        return json == null || json.isBlank();
    }

    private <T> T parse(String json, TypeReference<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            log.error("使用帮助配置解析失败 json={}", json, e);
            throw new ServiceException("使用帮助配置读取失败：数据库中的 JSON 结构不合法");
        }
    }
}
