package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户收藏的流程实例，对应表 fe_wf_inst_favorite。
 * 与 fe_wf_proc_favorite（收藏流程定义）不同，此表用于收藏具体的流程实例。
 */
@Data
@TableName("fe_wf_inst_favorite")
public class InstFavoritePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 流程实例ID，与 InstInfoPO.instId 对应 */
    private String instId;

    /** 收藏时间 */
    private LocalDateTime createTime;
}
