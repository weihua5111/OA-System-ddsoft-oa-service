package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D3 治理切片公共字段基类：幂等键、租户、乐观锁版本与审计时间。 */
@Data
public abstract class D3SliceEntity implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String bizKey;
    private String status;
    private String origin;
    private String payloadJson;
    private String snapshotJson;
    private Integer version;
    private String requestKey;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
