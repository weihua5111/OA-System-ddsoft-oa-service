package org.flowengine.home.domain.model.home.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户收藏分组聚合根（领域模型）。
 *
 * <p>DDD 视角：分组是一对多关联聚合，对应 {@code fe_user_group} 与 {@code fe_user_group_user} 两张表。
 * 本聚合根只承载分组本体（{@code fe_user_group}）；组成员关系由独立聚合
 * {@link UserGroupUser} 维护，二者通过 {@code groupId} 软关联，避免聚合根过重。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserGroup implements Serializable {

    private Long id;

    /** 所属用户 ID */
    private String userId;

    /** 分组显示名称 */
    private String groupName;

    /** 父分组 ID，多级时使用，简单实现默认 "0" */
    private String parentId;

    /** 排序号，升序展示 */
    private Integer sortOrder;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantCode;
}
