package org.flowengine.common.oss.entity;

import lombok.Data;
import lombok.Builder;

/**
 * 上传返回体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class UploadResult {

    /**
     * 文件路径
     */
    private String url;

    /**
     * 文件名
     */
    private String filename;

    /**
     * 已上传对象的实体标记（用来校验文件）
     */
    private String eTag;

    /**
     * 原始文件名
     */
    private String originalFilename;

    /**
     * 文件大小
     */
    private Long size;

    /**
     * 文件扩展名
     */
    private String ext;

    /**
     * OSS文件ID
     */
    private Long ossId;

}
