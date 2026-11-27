package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 目录树节点。
 * 20261127-chenweihua：children 永远非 null（前端直接 v-for，不需要判空）；
 * articleCount 为本节点直属文档数，父节点需要合计时由前端累加（避免服务端重复遍历）。
 */
@Data
@Schema(description = "目录树节点")
public class CategoryNodeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String spaceId;

    private String parentId;

    private String name;

    private Integer sort;

    @Schema(description = "直属已发布文档数")
    private Long articleCount;

    private List<CategoryNodeVO> children = new ArrayList<>();
}
