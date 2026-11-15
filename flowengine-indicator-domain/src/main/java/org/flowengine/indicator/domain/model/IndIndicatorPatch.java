package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 指标更新补丁（契约 Partial&lt;Indicator&gt;）。全部字段装箱/可空：
 * null 表示「本次不改」，只应用非 null 字段（演示层 Object.assign 语义）。
 * 不复用 IndIndicator 接收补丁：其 dir/base/target/precision 是 primitive，
 * 反序列化缺省会落 0，无法区分「未填」与「改成 0」。
 * relations 不在补丁里应用：关系有独立保存端点（relationSave），避免双写入口。
 */
@Data
@Schema(description = "指标更新补丁")
public class IndIndicatorPatch {

    private String code;

    private String name;

    private String domain;

    private String unit;

    private String kind;

    private Integer dir;

    private String dept;

    private Double base;

    private Double target;

    private String source;

    private String cycle;

    private String definition;

    private String formula;

    private Integer precision;

    private List<String> boards;

    private String levels;

    private String firstOut;

    private String status;

    private String monitorStatus;

    private String ingestStatus;

    private List<IndCaliber> calibers;

    private IndTech tech;

    private String ownerBiz;

    private String ownerData;

    private String level;

    private IndSemantic semantics;

    private String dataUpdatedAt;
}