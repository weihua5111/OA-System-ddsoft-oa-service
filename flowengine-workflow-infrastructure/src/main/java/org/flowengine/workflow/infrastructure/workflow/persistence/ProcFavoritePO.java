package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户收藏的流程定义（procKey），对应表 fe_wf_proc_favorite（需建表，见文档）。
 */
@Data
@TableName("fe_wf_proc_favorite")
public class ProcFavoritePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("user_id")
    private String userId;

    /** 流程定义 Key，与 WorkflowModelPO.modelKey 对应 */
    @TableField("proc_key")
    private String procKey;

    @TableField("create_time")
    private LocalDateTime createTime;
}
