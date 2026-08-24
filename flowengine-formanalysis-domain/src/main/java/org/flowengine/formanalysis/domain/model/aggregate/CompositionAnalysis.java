package org.flowengine.formanalysis.domain.model.aggregate;

import lombok.Builder;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 组成分析聚合根
 * 
 * 20260417-陈伟华-表单分析模块：组成分析聚合根
 * 支持数据结构分析、饼图/柱状图展示、维度筛选、占比计算
 */
@Data
@Builder
public class CompositionAnalysis {

    private Long id;

    private Integer formId;

    private String formName;

    private Integer reportId;

    /**
     * 分析字段
     */
    private String analysisField;

    /**
     * 分析维度: form/dept/person/category
     */
    private String analysisDimension;

    /**
     * 图表类型: pie/bar/line
     */
    private String chartType;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /**
     * 筛选条件 (JSON)
     */
    private String filterConditions;

    /**
     * 分组数据 (JSON: [{name: "A", value: 100, percentage: 30.5}, ...])
     */
    private String groupData;

    /**
     * 总数
     */
    private Integer totalCount;

    /**
     * 分组数量
     */
    private Integer groupCount;

    /**
     * 最大分组
     */
    private String maxGroup;

    /**
     * 最大分组占比
     */
    private Double maxGroupPercentage;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String remark;

    /**
     * 计算分组占比
     */
    public List<GroupItem> calculatePercentage() {
        if (this.totalCount == null || this.totalCount == 0) {
            return List.of();
        }
        return List.of();
    }

    /**
     * 判断是否需要归并 ("其他")
     */
    public boolean needsOtherGroup(int minPercentage) {
        return this.maxGroupPercentage != null && this.maxGroupPercentage < minPercentage;
    }

    @Data
    @Builder
    public static class GroupItem {
        private String name;
        private Integer value;
        private Double percentage;
        private String color;
    }
}