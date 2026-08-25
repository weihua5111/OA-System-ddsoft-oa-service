package org.flowengine.infrastructure.topology.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 20260417-拓扑图分享成员持久化对象
 * 对应数据库表 sys_topology_member
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_topology_member")
public class TopologyMemberPO extends BaseDO {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 拓扑图ID */
    private Long topologyId;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userImage;

    /** 是否收藏：0-未收藏 1-已收藏 */
    private String isLove;

    /** 分享明细ID */
    private String shareId;

    /** 成员类型：0-可编辑 1-只读 */
    private String memberType;

    /** 备注 */
    private String remark;
}