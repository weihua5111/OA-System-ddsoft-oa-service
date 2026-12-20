package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class Attachment extends AssetBaseEntity {

    private Long assetId;
    private Long fileId;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String attachType;
}
