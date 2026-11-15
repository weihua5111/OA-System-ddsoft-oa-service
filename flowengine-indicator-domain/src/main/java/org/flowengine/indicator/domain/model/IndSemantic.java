package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 语义层定义（契约 SemanticEntity），库中以 semantics_json 整体存储。
 * table 字段在 Java 侧非保留字，直接同名映射，JSON 输出即契约的 table。
 */
@Data
@Schema(description = "指标语义层定义")
public class IndSemantic {

    private String entity;

    private String grain;

    private String measure;

    /** sum/avg/count/distinct/ratio */
    private String measureType;

    private List<String> filters;

    private String additive;

    private List<IndSemanticDim> dimensions;

    private String srcSystem;

    private String table;

    private String ownerBiz;

    private String ownerData;
}