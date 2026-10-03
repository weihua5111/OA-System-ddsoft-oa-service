package org.flowengine.avue.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.formula.FormulaColumn;
import org.flowengine.avue.application.formula.FormulaColumnParser;
import org.flowengine.avue.application.summary.SummaryColumn;
import org.flowengine.avue.application.summary.SummaryConfigParser;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 20261003-chenweihua：G4 公式/汇总运行时配置装配服务
 * <p>
 * 意图：替数据服务层从 avue_config.option_json 里一次性解析出两类扩展配置——
 * 公式列（formula 扩展位）与汇总列（summary 扩展位），供 page/get 回显计算、
 * add/edit 物化写回、列合计展示使用。配置与数据读写解耦：option_json 损坏、
 * configId 非法、无配置一律返回空配置，绝不影响列表/保存主链路。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormulaConfigService {

    private final AvueConfigRepository avueConfigRepository;
    private final ObjectMapper objectMapper;

    /** 一次解析出的运行时配置：公式列 + 汇总列（均为声明顺序） */
    public record RuntimeConfig(List<FormulaColumn> formulas, List<SummaryColumn> summaries) {
        public static final RuntimeConfig EMPTY = new RuntimeConfig(List.of(), List.of());
    }

    /**
     * 解析配置。
     *
     * @param configId avue 配置 ID（与 avue_config.id 对应）
     */
    public RuntimeConfig resolve(String configId) {
        if (StringUtils.isBlank(configId)) {
            return RuntimeConfig.EMPTY;
        }
        long id;
        try {
            id = Long.parseLong(configId.trim());
        } catch (NumberFormatException e) {
            return RuntimeConfig.EMPTY;
        }
        AvueConfig config = avueConfigRepository.selectById(id);
        if (config == null || StringUtils.isBlank(config.getOptionJson())) {
            return RuntimeConfig.EMPTY;
        }
        try {
            JsonNode root = objectMapper.readTree(config.getOptionJson());
            JsonNode columns = root.get("column");
            if (columns == null || !columns.isArray()) {
                return RuntimeConfig.EMPTY;
            }
            List<Map<String, Object>> columnList = objectMapper.convertValue(
                    columns, new TypeReference<>() {
                    });
            return new RuntimeConfig(FormulaColumnParser.parse(columnList), SummaryConfigParser.parse(columnList));
        } catch (Exception e) {
            log.warn("[FormulaConfig] optionJson 解析失败, configId={}: {}", configId, e.getMessage());
            return RuntimeConfig.EMPTY;
        }
    }
}