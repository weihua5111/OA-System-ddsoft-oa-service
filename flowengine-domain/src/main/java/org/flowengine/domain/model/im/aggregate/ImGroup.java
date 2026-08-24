package org.flowengine.domain.model.im.aggregate;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM群组实体
 * 管理群组信息
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class ImGroup implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 群组ID */
    private String id;

    /** 群组名称 */
    private String groupName;

    /** 群组头像 */
    private String avatar;

    /** 群组描述 */
    private String description;

    /** 群组类型: normal-普通群 chat-聊天群 */
    private String groupType;

    /** 群主用户ID */
    private Long ownerId;

    /** 群主人用户名 */
    private String ownerName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 成员数量 */
    private Integer memberCount;

    /** 最大成员数量 */
    private Integer maxMemberCount;

    /** 加入方式: 0-需审核 1-直接加入 2-禁止加入 */
    private String joinType;

    /** 群聊状态: 0-正常 1-全员禁言 2-解散 */
    private String status;

    /** 是否置顶: 0-否 1-是 */
    private String isTop;

    /** 是否保存到通讯录: 0-否 1-是 */
    private String isSaved;

    /** 群组扩展信息(JSON格式) */
    private String extData;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    private String delFlag;

    /** 备注 */
    private String remark;
}
