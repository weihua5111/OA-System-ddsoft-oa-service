package org.flowengine.workflow.infrastructure.portal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 笔记操作记录持久化对象
 * 对应表：fe_note_record
 */
@Data
@TableName("fe_note_record")
public class NoteRecordPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 笔记ID
     */
    private Long noteId;

    /**
     * 操作类型：create=创建，update=更新，delete=删除，restore=恢复，share=分享，like=点赞，comment=评论
     */
    private String operateType;

    /**
     * 操作描述
     */
    private String operateDesc;

    /**
     * 操作详情（JSON格式，记录变更前后）
     */
    private String operateDetail;

    /**
     * 操作者用户ID
     */
    private String operateBy;

    /**
     * 操作者名称
     */
    private String operateName;

    /**
     * 操作者IP
     */
    private String operateIp;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
