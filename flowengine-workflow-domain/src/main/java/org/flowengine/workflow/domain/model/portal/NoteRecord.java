package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 笔记操作记录领域模型（对应 fe_note_record 表）
 * <p>
 * 字段与 {@code NoteRecordPO} 逐字同名同序：DTO 转换与前端 JSON 都按驼峰键取值，改名即破坏 API 契约。
 * <p>
 * 20261013-A0-2 lane A：application 层不再穿透 NoteRecordPO，改由本模型承载。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class NoteRecord {

    /** 主键ID */
    private Long id;

    /** 笔记ID */
    private Long noteId;

    /** 操作类型：create=创建，update=更新，delete=删除，restore=恢复，share=分享，like=点赞，comment=评论 */
    private String operateType;

    /** 操作描述 */
    private String operateDesc;

    /** 操作详情（JSON格式，记录变更前后） */
    private String operateDetail;

    /** 操作者用户ID */
    private String operateBy;

    /** 操作者名称 */
    private String operateName;

    /** 操作者IP */
    private String operateIp;

    /** 创建时间 */
    private LocalDateTime createTime;
}
