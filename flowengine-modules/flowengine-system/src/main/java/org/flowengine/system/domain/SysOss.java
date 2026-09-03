package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.tenant.core.TenantEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OSS对象存储对象
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_oss")
public class SysOss extends TenantEntity {

    /**
     * 对象存储主键
     */
    @TableId(value = "oss_id")
    private Long ossId;

    /**
     * 文件名（存储文件名）
     */
    private String fileName;

    /**
     * 原始文件名
     */
    private String originalName;

    /**
     * 文件后缀名
     */
    private String fileSuffix;

    /**
     * 访问URL路径（相对路径）
     * 格式: /{module}/{yyyy-MM}/{filename}
     * 示例: /workflow/2026-07/abc123_1234567890.png
     */
    private String url;

    /**
     * 存储服务商
     * local=本地磁盘, minio=MinIO, aliyun=阿里云, qiniu=七牛云, qcloud=腾讯云
     */
    private String service;

    /**
     * 所属模块
     * workflow=工作流, filemanager=文件管理器, common=通用, avatar=头像 等
     * 使用 FlowEngineFileUploadUtils.MODULE_* 常量
     */
    private String module;

    /**
     * 年月
     * 格式: YYYY-MM，如: 2026-07
     */
    private String yearMonth;

    /**
     * 文件大小（字节）
     */
    private Long fileSize;

    /**
     * 文件MIME类型
     * 如: image/png, application/pdf, text/plain
     */
    private String contentType;

    /**
     * 扩展字段1（存储文件额外信息JSON）
     */
    private String ext1;

}
