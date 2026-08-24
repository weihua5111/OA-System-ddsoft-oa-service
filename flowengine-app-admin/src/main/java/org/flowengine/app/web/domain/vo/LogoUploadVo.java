package org.flowengine.app.web.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Logo上传响应视图对象 logo_upload_vo
 */
@Data
public class LogoUploadVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 文件名 */
    private String fileName;

    /** 文件路径 */
    private String filePath;

    /** 文件大小 */
    private Long fileSize;

    /** 文件类型 */
    private String fileType;

    /** OSS ID */
    private Long ossId;

    /** URL */
    private String url;
}
