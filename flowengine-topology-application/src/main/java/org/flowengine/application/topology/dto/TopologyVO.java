package org.flowengine.application.topology.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260417-拓扑图VO（视图对象）
 */
@Data
public class TopologyVO {

    /** 主键ID */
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

    /** 创建者 */
    private String createBy;

    /** 创建者名称 */
    private String createByName;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    /** 成员数量 */
    private Integer memberCount;

    /** 是否已收藏 */
    private Boolean isLoved;

    /** 分享信息列表 */
    private List<ShareInfoVO> shareInfoList;
}
