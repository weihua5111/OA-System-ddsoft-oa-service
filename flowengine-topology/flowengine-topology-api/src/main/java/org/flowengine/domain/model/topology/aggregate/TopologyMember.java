package org.flowengine.domain.model.topology.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 20260417-拓扑图分享成员实体
 * 迁移自 jeespring-topology/TopologyMember.java
 *
 * 记录拓扑图的成员信息和收藏状态
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopologyMember {

    public enum MemberType {
        EDITOR("0", "可编辑人员"),
        VIEWER("1", "只读人员");

        private final String code;
        private final String desc;

        MemberType(String code, String desc) {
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
}
