package org.flowengine.infrastructure.topology.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 20260417-拓扑图分享信息持久化对象
 * 对应数据库表 sys_topology_share_info
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_topology_share_info")
public class TopologyShareInfoPO extends BaseDO {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 拓扑图ID */
    private Long topologyId;

    /** 拓扑图名称 */
    private String topologyName;

    /** 分享类型：1-内部只查看 2-内部可编辑 3-外部只查看 4-外部可编辑 */
    private String shareType;

    /** 分享人ID */
    private Long shareUserId;

    /** 分享人名称 */
    private String shareUserName;

    /** 分享状态：0-分享中 1-取消分享 */
    private String status;

    /** 分享链接 */
    private String shareUrl;

    /** 分享码（用于无权限访问） */
    private String shareCode;

    /** 外部人员手机号列表（逗号分隔） */
    private String sharePhones;

    /** 分享有效期开始时间 */
    private LocalDateTime validStartTime;

    /** 分享有效期结束时间 */
    private LocalDateTime validEndTime;

    /** 是否需要密码：0-否 1-是 */
    private String needPassword;

    /** 访问密码（加密存储） */
    private String accessPassword;

    /** 备注 */
    private String remark;
}
