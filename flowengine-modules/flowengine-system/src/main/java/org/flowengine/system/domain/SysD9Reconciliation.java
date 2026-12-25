package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 对账记录：保存预期与实际金额差异，便于后续人工核查。 */
@Data
@TableName("sys_d9_reconciliation")
public class SysD9Reconciliation implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String batchNo;
    private String orderNo;
    private Long expectedCents;
    private Long actualCents;
    private Boolean mismatch;
    private String status;
    private LocalDateTime createdAt;
}
