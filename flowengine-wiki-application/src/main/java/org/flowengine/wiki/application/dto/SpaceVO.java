package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 空间出参。
 * 20261127-chenweihua：id 一律 String（雪花 19 位超 JS 安全整数）；
 * articleCount 为实时聚合的已发布文档数，不做冗余列。
 */
@Data
@Schema(description = "空间")
public class SpaceVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String name;

    private String description;

    private String icon;

    private Integer sort;

    @Schema(description = "0 正常 / 1 停用")
    private String status;

    @Schema(description = "已发布文档数")
    private Long articleCount;
}
