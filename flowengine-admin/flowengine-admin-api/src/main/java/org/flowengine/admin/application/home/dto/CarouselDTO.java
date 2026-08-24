package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 轮播图DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "轮播图DTO")
public class CarouselDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "轮播图ID")
    private String id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "图片URL")
    private String imageUrl;

    @Schema(description = "跳转链接")
    private String linkUrl;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "状态: active-激活, inactive-未激活")
    private String status;

    @Schema(description = "展示位置: home-首页, workgroup-工作组, special-专题页")
    private String position;
}
