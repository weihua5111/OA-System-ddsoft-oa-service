package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/** studio_vision_asset 持久化对象（STUDIO-AI-21）。 */
@Data
@Accessors(chain = true)
@TableName("studio_vision_asset")
public class StudioVisionAssetPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String tenantId;
    private Long projectId;
    private String ownerId;
    private String assetName;
    private String format;
    private String mimeType;
    private Long fileSize;
    private Integer width;
    private Integer height;
    private String sha256;
    private String storageRef;
    private Boolean exifStripped;
    private Boolean metadataStripped;
    private String virusScanStatus;
    private String status;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
