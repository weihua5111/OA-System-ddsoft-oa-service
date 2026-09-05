package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.domain.repository.FormDesignRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.model.form.FormDesignVO;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 表单设计统计服务
 * 职责：表单设计相关的统计和图表功能
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 
 * @author ChenWeihua
 * @since JDK 25
 * @update 2026-09-05 重构为使用FormDesignRepository替代FormDesignMapper
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含表单设计统计查询，用于表单设计监控，不适合简单的Repository端口抽象")
public class ProcessFormDesignStatsService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessFormDesignStatsService.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final FormDesignRepository formDesignRepository;
    private final InstInfoRepository instInfoRepository;

    /**
     * 获取表单设计统计数据
     */
    public Map<String, Object> getFormDesignStats() {
        log.info("获取表单设计统计数据");
        Map<String, Object> result = new HashMap<>();

        try {
            List<FormDesignVO> forms = formDesignRepository.getDeployedList();

            long totalForms = forms.size();
            long publishedForms = forms.stream()
                    .filter(form -> form.getStatus() != null && form.getStatus() == 1)
                    .count();
            long draftForms = forms.stream()
                    .filter(form -> form.getStatus() == null || form.getStatus() == 0)
                    .count();

            // 兼容旧端统计口径：字段总数来自表单json根节点components/fields长度，解析失败按0处理避免污染总数。
            long totalFields = forms.stream()
                    .mapToLong(this::countFormFields)
                    .sum();

            result.put("totalForms", totalForms);
            result.put("publishedForms", publishedForms);
            result.put("draftForms", draftForms);
            result.put("totalFields", totalFields);
        } catch (Exception e) {
            log.error("获取表单设计统计异常", e);
            result.put("totalForms", 0);
            result.put("publishedForms", 0);
            result.put("draftForms", 0);
            result.put("totalFields", 0);
        }

        return result;
    }

    /**
     * 获取表单设计统计图表
     */
    public Map<String, Object> getFormDesignChart(String startDate, String endDate) {
        log.info("获取表单设计统计数据: startDate={}, endDate={}", startDate, endDate);

        Map<String, Object> result = new HashMap<>();

        try {
            // 查询所有已部署的表单
            List<FormDesignVO> allForms = formDesignRepository.getDeployedList();

            // 统计总数
            long totalForms = allForms.size();

            // 统计已部署数量
            long deployedForms = allForms.stream()
                    .filter(f -> f.getStatus() != null && f.getStatus() == 1)
                    .count();

            // 统计草稿数量
            long draftForms = allForms.stream()
                    .filter(f -> f.getStatus() != null && f.getStatus() == 0)
                    .count();

            // 按版本统计
            Map<Integer, Long> versionCount = allForms.stream()
                    .filter(f -> f.getVersion() != null)
                    .collect(Collectors.groupingBy(FormDesignVO::getVersion, Collectors.counting()));

            // 按月份统计新增表单
            Map<String, Long> monthlyCount = allForms.stream()
                    .filter(f -> f.getCreateTime() != null)
                    .collect(Collectors.groupingBy(
                            f -> f.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM")),
                            Collectors.counting()
                    ));

            // 图表数据 - 表单使用趋势（近6个月）
            List<Map<String, Object>> usageTrend = new ArrayList<>();
            LocalDate today = LocalDate.now();
            for (int i = 5; i >= 0; i--) {
                String monthKey = today.minusMonths(i).format(DateTimeFormatter.ofPattern("yyyy-MM"));
                Map<String, Object> monthData = new HashMap<>();
                monthData.put("month", monthKey);
                monthData.put("count", monthlyCount.getOrDefault(monthKey, 0L));
                usageTrend.add(monthData);
            }

            // 图表数据 - 表单状态分布（饼图数据）
            List<Map<String, Object>> statusDistribution = new ArrayList<>();
            Map<Integer, String> statusNames = Map.of(0, "草稿", 1, "已部署");
            for (Map.Entry<Integer, Long> entry : Map.of(0, draftForms, 1, deployedForms).entrySet()) {
                Map<String, Object> statusData = new HashMap<>();
                statusData.put("status", entry.getKey());
                statusData.put("statusName", statusNames.getOrDefault(entry.getKey(), "未知"));
                statusData.put("count", entry.getValue());
                statusData.put("percentage", totalForms > 0 ? Math.round(entry.getValue() * 100.0 / totalForms * 100) / 100.0 : 0.0);
                statusDistribution.add(statusData);
            }

            // 图表数据 - 版本分布（柱状图数据）
            List<Map<String, Object>> versionDistribution = new ArrayList<>();
            for (Map.Entry<Integer, Long> entry : versionCount.entrySet()) {
                Map<String, Object> versionData = new HashMap<>();
                versionData.put("version", "V" + entry.getKey());
                versionData.put("count", entry.getValue());
                versionDistribution.add(versionData);
            }

            // 组装结果
            result.put("totalForms", totalForms);
            result.put("deployedForms", deployedForms);
            result.put("draftForms", draftForms);
            result.put("versionCount", versionCount);
            result.put("usageTrend", usageTrend);
            result.put("statusDistribution", statusDistribution);
            result.put("versionDistribution", versionDistribution);
            result.put("success", true);

            log.info("获取表单设计统计图表完成: totalForms={}, deployedForms={}, draftForms={}",
                    totalForms, deployedForms, draftForms);
        } catch (Exception e) {
            log.error("获取表单设计统计图表异常", e);
            result.put("totalForms", 0);
            result.put("deployedForms", 0);
            result.put("draftForms", 0);
            result.put("versionCount", new HashMap<>());
            result.put("usageTrend", List.of());
            result.put("statusDistribution", List.of());
            result.put("versionDistribution", List.of());
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 获取表单使用统计
     */
    public Map<String, Object> getFormUsageStats(String formId) {
        log.info("获取表单使用统计: formId={}", formId);

        Map<String, Object> result = new HashMap<>();

        try {
            // 查询使用该表单的流程实例数量
            long usedInInstCount = 0;
            if (formId != null && !formId.isBlank()) {
                List<InstInfo> instances = instInfoRepository.findByFormId(formId);
                usedInInstCount = instances.size();
            }

            // 查询该表单的版本数量
            long versionCount = 0;
            if (formId != null && !formId.isBlank()) {
                try {
                    FormDesignVO form = formDesignRepository.getById(Long.parseLong(formId))
                            .orElse(null);
                    if (form != null) {
                        versionCount = form.getVersion() != null ? form.getVersion() : 1;
                    }
                } catch (NumberFormatException e) {
                    log.warn("无效的表单ID格式: formId={}", formId);
                }
            }

            result.put("formId", formId);
            result.put("usedInInstCount", usedInInstCount);
            result.put("versionCount", versionCount);
            result.put("success", true);

            log.info("获取表单使用统计完成: formId={}, usedInInstCount={}", formId, usedInInstCount);
        } catch (Exception e) {
            log.error("获取表单使用统计异常: formId={}", formId, e);
            result.put("formId", formId);
            result.put("usedInInstCount", 0);
            result.put("versionCount", 0);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 统计表单字段数量
     */
    private long countFormFields(FormDesignVO form) {
        try {
            if (form.getJson() == null || form.getJson().isBlank()) {
                return 0;
            }
            JsonNode root = OBJECT_MAPPER.readTree(form.getJson());
            JsonNode components = root.path("components");
            if (components.isArray()) {
                return components.size();
            }
            JsonNode fields = root.path("fields");
            if (fields.isArray()) {
                return fields.size();
            }
            return 0;
        } catch (Exception e) {
            log.warn("解析表单字段数量失败: formId={}", form.getId(), e);
            return 0;
        }
    }
}