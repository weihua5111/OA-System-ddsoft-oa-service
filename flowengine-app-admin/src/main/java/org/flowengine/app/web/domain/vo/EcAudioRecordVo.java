package org.flowengine.app.web.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 录音记录视图对象
 */
@Data
@Schema(description = "录音记录视图对象")
public class EcAudioRecordVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "录音文件名")
    private String name;

    @Schema(description = "录音路径")
    private String path;

    @Schema(description = "时长（秒）")
    private Integer duration;

    @Schema(description = "大小（字节）")
    private Long size;

    @Schema(description = "存储类型：local/oss")
    private String storageType;

    @Schema(description = "创建时间")
    private String createTime;
}
