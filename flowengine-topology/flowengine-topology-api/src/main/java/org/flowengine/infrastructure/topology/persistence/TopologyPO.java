package org.flowengine.infrastructure.topology.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 20260417-拓扑图持久化对象
 * 对应数据库表 sys_topology
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_topology")
public class TopologyPO extends BaseDO {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 拓扑图名称 */
    private String topologyName;

    /** 拓扑图存储路径/URL */
    private String topologyUrl;

    /** 拓扑图类型 */
    private String type;

    /** 描述 */
    private String description;

    /** 封面图路径 */
    private String cover;

    /** 编辑次数 */
    private Integer updateCounts;

    /** 点赞次数 */
    private Integer loveCounts;

    /** 查看次数 */
    private Integer lookCounts;

    /** 状态 */
    private String status;

    /** 备注 */
    private String remark;
}