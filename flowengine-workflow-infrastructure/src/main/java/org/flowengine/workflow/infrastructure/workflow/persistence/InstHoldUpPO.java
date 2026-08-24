package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例挂起持久化对象 - 对应 fe_wf_inst_hold_up 表
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_wf_inst_hold_up")
public class InstHoldUpPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 挂起用户ID */
    private Long holdUpUserId;

    /** 挂起用户名称 */
    private String holdUpUserName;

    /** 挂起时间 */
    private LocalDateTime holdUpTime;

    /** 挂起原因 */
    private String holdUpReason;

    /** 恢复用户ID（恢复时填写） */
    private Long activateUserId;

    /** 恢复用户名称（恢复时填写） */
    private String activateUserName;

    /** 恢复时间（恢复时填写） */
    private LocalDateTime activateTime;

    /** 恢复原因（恢复时填写） */
    private String activateReason;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableLogic
    private Integer delFlag;
}
