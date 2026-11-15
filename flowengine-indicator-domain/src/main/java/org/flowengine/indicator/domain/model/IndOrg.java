package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 组织树节点（契约 Org：id/name/level/children）。
 * 字段名与前端 types/api/indicator.ts 完全一致，直接序列化即为契约形状，不做二次映射。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "组织树节点")
public class IndOrg {

    private String id;

    private String name;

    private int level;

    /** 叶子节点不带 children 键（前端 children?: Org[]） */
    private List<IndOrg> children;
}