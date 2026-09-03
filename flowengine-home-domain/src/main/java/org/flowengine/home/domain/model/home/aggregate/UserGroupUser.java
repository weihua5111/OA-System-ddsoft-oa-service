package org.flowengine.home.domain.model.home.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 分组-用户关联聚合根（领域模型）。
 *
 * <p>DDD 视角：作为独立聚合承载"成员-分组"关系，避免与 {@link UserGroup} 聚合根耦合。
 * 由 {@code UserGroupUserRepository} 单独持久化。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserGroupUser implements Serializable {

    private Long id;

    /** 关联的分组 ID */
    private Long groupId;

    /** 用户 ID */
    private String userId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantCode;
}
