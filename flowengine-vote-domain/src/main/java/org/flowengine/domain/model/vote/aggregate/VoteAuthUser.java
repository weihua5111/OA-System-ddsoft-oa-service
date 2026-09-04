package org.flowengine.domain.model.vote.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 投票授权用户聚合根
 * <p>
 * 用于 getAuthUserList 查询结果承载，包含用户 ID 和用户名称。
 * 数据来源于 vote_user 表 join 用户表。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoteAuthUser {

    /** 用户 ID */
    private Long id;

    /** 用户名称 */
    private String name;
}
