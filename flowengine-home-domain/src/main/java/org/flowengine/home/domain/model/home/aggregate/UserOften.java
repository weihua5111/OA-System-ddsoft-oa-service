package org.flowengine.home.domain.model.home.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 常用联系人聚合根（领域模型）。
 *
 * <p>DDD 视角：常用联系人是用户与系统交互产生的行为偏好，独立聚合。
 * 使用次数与最近时间由 {@code FeUserOftenRepositoryImpl} 在持久化时自动维护。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserOften implements Serializable {

    private Long id;

    /** 所属用户 ID */
    private String userId;

    /** 常用联系人 ID */
    private String oftenUserId;

    /** 常用联系人显示名称 */
    private String oftenUserName;

    /** 被使用次数 */
    private Integer useCount;

    /** 最近一次使用时间 */
    private LocalDateTime lastUseTime;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantCode;
}
