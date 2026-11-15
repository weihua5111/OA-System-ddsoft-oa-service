package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 操作日志（写操作审计留痕）持久化对象（ind_ops_log）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_ops_log")
public class IndOpsLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private String userName;

    private String dept;

    private String action;

    private String objectType;

    private String objectId;

    /** 变更前快照 */
    private String beforeJson;

    /** 变更后快照 */
    private String afterJson;

    private String ip;

    private LocalDateTime createdAt;

    private String tenantId;
}
