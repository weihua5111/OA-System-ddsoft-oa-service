package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 指标字典（契约 Indicator）。字段名与前端 types/api/indicator.ts 一一对应，直接序列化即契约形状。
 * precision 是契约字段名（DB 列 precision_val，映射在 converter）；level 是指标分层（一级/二级/三级），
 * 与组织树的 level（数字层级）不是一回事。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "指标字典")
public class IndIndicator {

    private String id;

    private String code;

    private String name;

    private String domain;

    private String unit;

    /** amount 量指标 / rate 率指标 */
    private String kind;

    /** 1 正向（越大越好）/ -1 负向（越小越好） */
    private int dir;

    private String dept;

    private double base;

    private double target;

    private String source;

    private String cycle;

    private String definition;

    private String formula;

    /** 小数位（DB 列 precision_val） */
    private int precision;

    private List<String> boards;

    private String levels;

    private String firstOut;

    private String status;

    private String monitorStatus;

    private String ingestStatus;

    private List<IndCaliber> calibers;

    private IndTech tech;

    /** 业务责任人（口径与业务解释） */
    private String ownerBiz;

    /** 数据责任人（采集与质量） */
    private String ownerData;

    /** 指标分层：一级=企业级结果指标／二级=部门过程指标／三级=岗位行为指标 */
    private String level;

    /** 语义层定义（实体/维度/度量/指标四层） */
    private IndSemantic semantics;

    /** 指标关系：构成/关联/层级（列表/详情不带，relations 端点单独给） */
    private List<IndRelation> relations;

    /** 最近一次数据更新时间（YYYY-MM-DD HH:mm）；缺失表示从未出数 */
    private String dataUpdatedAt;
}