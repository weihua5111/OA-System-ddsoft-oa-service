package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户上下级关系持久化对象 —— 对应表 sys_user_relation。
 *
 * <p>20260805-P0-fix (#20)：原 sys_user 表不含 leader_id 字段，
 * 新增本表存储用户上下级关系（一人可有多个上级，对应"矩阵管理"）。
 *
 * <p>字段说明：
 * <ul>
 *   <li>userId        —— 用户的 user_id</li>
 *   <li>parentUserId  —— 该用户的上级 user_id</li>
 *   <li>tenantId      —— 租户隔离</li>
 *   <li>delFlag       —— 0=有效，1=已删除</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
@TableName("sys_user_relation")
public class SysUserRelationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private Long parentUserId;

    private String tenantId;

    private String delFlag;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
