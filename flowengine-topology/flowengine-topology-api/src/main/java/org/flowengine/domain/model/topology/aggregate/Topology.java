package org.flowengine.domain.model.topology.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260417-拓扑图聚合根
 * 迁移自 jeespring-topology/Topology.java
 *
 * 拓扑图实体：管理拓扑图的上传、分享、成员权限
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Topology {

    public enum StatusEnum {
        NORMAL("0", "正常"),
        DISABLED("1", "禁用"),
        DELETED("2", "已删除");

        private final String code;
        private final String desc;

        StatusEnum(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public String getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }
    }

    /**
     * 分享类型枚举
     * 20260417-新增：支持内外部人员不同权限
     */
    public enum ShareTypeEnum {
        INSIDERS_ONLY_VIEW("1", "内部人员只查看"),
        INTERNAL_STAFF_CAN_BE_EDITED("2", "内部人员可编辑"),
        OUTSIDERS_ONLY_VIEW("3", "外部人员只查看"),
        OUTSIDERS_STAFF_CAN_BE_EDITED("4", "外部人员可编辑");

        private final String code;
        private final String desc;

        ShareTypeEnum(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public String getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }
    }

    /**
     * 分享状态枚举
     */
    public enum ShareStatusEnum {
        SHARING("0", "分享中"),
        CANCELLED("1", "已取消");

        private final String code;
        private final String desc;

        ShareStatusEnum(String code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public String getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }
    }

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

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    private String delFlag;

    /** 备注 */
    private String remark;

    /** 租户编号 */
    private Long tenantId;

    /** 分享成员列表 */
    private List<TopologyMember> memberList;

    /** 分享信息列表 */
    private List<TopologyShareInfo> shareInfoList;
}
