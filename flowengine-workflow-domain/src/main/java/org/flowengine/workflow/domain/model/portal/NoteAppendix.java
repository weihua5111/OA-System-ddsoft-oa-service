package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 笔记附件领域模型（对应 fe_note_appendix 表）
 * <p>
 * 字段与 {@code NoteAppendixPO} 逐字同名同序：DTO 转换与前端 JSON 都按驼峰键取值，改名即破坏 API 契约。
 * <p>
 * 20261013-A0-2 lane A：application 层不再穿透 NoteAppendixPO，改由本模型承载。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class NoteAppendix {

    /** 主键ID */
    private Long id;

    /** 笔记ID */
    private Long noteId;

    /** 文件ID（关联文件系统） */
    private Long fileId;

    /** 文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件类型（MIME类型） */
    private String fileType;

    /** 文件URL（MinIO/本地存储路径） */
    private String fileUrl;

    /** 文件扩展名 */
    private String fileExt;

    /** 排序号 */
    private Integer sortOrder;

    /** 备注说明 */
    private String remark;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
