package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * CRM 任务附件登记入参。
 * 20261123-chenweihua：文件本体先走统一附件上传（/admin/file_upload/direct，crm 目录），
 * 上传成功后前端把文件元数据提交到这里登记进任务的 attachments jsonb 列。
 * id / 上传人 / 上传时间由服务端生成，不接受前端传入 —— 否则上传人可以伪造。
 */
@Data
public class TaskAttachmentCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 文件名（含扩展名） */
    private String name;

    /** 统一上传返回的访问地址（fileHref） */
    private String url;

    /** 文件字节数 */
    private Long size;
}