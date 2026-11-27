package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 目录新建/编辑入参。
 * 20261127-chenweihua：spaceId 只在新建时生效（编辑不允许跨空间移动）；
 * parentId 传 0 或空表示一级目录。
 */
@Data
@Schema(description = "目录保存入参")
public class CategoryCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "所属空间 id（新建必填）")
    private String spaceId;

    @Schema(description = "父目录 id，0 或空表示一级目录")
    private String parentId;

    @Schema(description = "目录名称，最长 50 字")
    private String name;

    @Schema(description = "排序值，越小越靠前")
    private Integer sort;
}
