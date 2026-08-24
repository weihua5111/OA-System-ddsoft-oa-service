package org.flowengine.admin.application.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用版本VO
 *
 * @author ChenWeihua
 */
@Data
@Schema(description = "应用版本VO")
public class AppVersionVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "应用ID")
    private Long appId;

    @Schema(description = "版本号")
    private String version;

    @Schema(description = "版本名称")
    private String versionName;

    @Schema(description = "更新日志")
    private String changeLog;

    @Schema(description = "安装包路径")
    private String filePath;

    @Schema(description = "文件大小(字节)")
    private Long fileSize;

    @Schema(description = "下载地址")
    private String downloadUrl;

    @Schema(description = "是否强制更新")
    private String isForceUpdate;

    @Schema(description = "是否最新版本")
    private String isLatest;

    @Schema(description = "最低App版本要求")
    private String minAppVersion;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "创建者")
    private String createBy;
}
