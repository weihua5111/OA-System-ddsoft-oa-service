package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 印章使用记录PO
 */
@Data
@TableName("fe_wf_stamp_usage")
public class UserStampUsagePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 印章ID */
    private Long stampId;

    /** 业务类型: contract/flow_instance/attachment */
    private String businessType;

    /** 业务ID */
    private String businessId;

    /** 用户ID */
    private String userId;

    /** 使用时间 */
    private LocalDateTime useTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
