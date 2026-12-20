package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_attachment")
public class AttachmentPO extends AssetBasePO {

    private Long assetId;
    private Long fileId;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String attachType;
}
