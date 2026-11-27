package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 空间新建/编辑入参。
 * 20261127-chenweihua：status 只在编辑时生效（新建一律启用），空值由服务端补默认。
 */
@Data
@Schema(description = "空间保存入参")
public class SpaceCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "空间名称，最长 50 字")
    private String name;

    @Schema(description = "空间说明，最长 500 字")
    private String description;

    @Schema(description = "图标名")
    private String icon;

    @Schema(description = "排序值，越小越靠前")
    private Integer sort;

    @Schema(description = "状态：0 正常 / 1 停用")
    private String status;
}
