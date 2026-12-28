package org.flowengine.studio.domain.ai.vision;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Studio 视觉复刻受管参考图资产（studio_vision_asset）。
 * <p>
 * 20261227-chenweihua STUDIO-AI-21：图片上传/粘贴后的受管资产登记，记录格式、尺寸、
 * sha256、轮存储引用、EXIF/元数据剥离与病毒扫描结论；原图 base64 不落库、不入日志。
 */
@Data
@Accessors(chain = true)
public class StudioVisionAsset implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String tenantId;
    private Long projectId;
    private String ownerId;
    private String assetName;
    /** PNG / JPEG / WEBP */
    private String format;
    private String mimeType;
    private Long fileSize;
    private Integer width;
    private Integer height;
    private String sha256;
    /** 受管存储引用（内容寻址相对路径） */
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
