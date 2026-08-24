package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档编辑器审阅记录 - 对应 oa_instinfo_ueditor_log 表
 */
@Data
@TableName("fe_wf_instinfo_ueditor_log")
public class InstinfoUeditorLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 模板ID */
    private String templateId;

    /** 操作类型: view-查看, edit-编辑 */
    private String operationType;

    /** 操作人 */
    private String operator;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** IP地址 */
    private String ipAddress;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
