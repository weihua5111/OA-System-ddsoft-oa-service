package org.flowengine.domain.model.topology.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260417-拓扑图分享信息实体
 * 迁移自 jeespring-topology/TopologyShareInfo.java
 *
 * 管理拓扑图的分享链接、分享权限和有效期
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopologyShareInfo {

    public enum StatusEnum {
        SHARING("0", "分享中"),
        CANCELLED("1", "取消分享");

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

    /** 主键ID */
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

    /** 是否需要密码 */
    private String needPassword;

    /** 访问密码（加密存储） */
    private String accessPassword;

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

    /** 关联的分享成员列表 */
    private List<TopologyMember> memberList;
}
