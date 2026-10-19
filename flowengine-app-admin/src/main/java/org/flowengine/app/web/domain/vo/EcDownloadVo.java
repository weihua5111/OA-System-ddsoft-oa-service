package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 下载记录视图对象
 */
@Data
@Schema(description = "下载记录视图对象")
public class EcDownloadVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "文件名")
    private String name;

    @Schema(description = "下载地址")
    private String url;

    @Schema(description = "状态：downloading/completed/failed")
    private String status;

    @Schema(description = "进度百分比")
    private Integer progress;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;
}
