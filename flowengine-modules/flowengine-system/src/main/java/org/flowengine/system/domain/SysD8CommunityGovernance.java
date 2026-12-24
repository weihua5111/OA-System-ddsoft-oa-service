package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D8 社区治理记录：审核、申诉与积分流水。 */
@Data
@TableName("sys_d8_community_governance")
public class SysD8CommunityGovernance implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String subjectType;
    private Long subjectId;
    private Long actorId;
    private String action;
    private String status;
    private Integer riskScore;
    private String reason;
    private Integer pointsDelta;
    private String requestKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
