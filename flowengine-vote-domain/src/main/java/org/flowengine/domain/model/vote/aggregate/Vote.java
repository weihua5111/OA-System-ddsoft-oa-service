package org.flowengine.domain.model.vote.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260417-投票聚合根
 * 迁移自 jeespring-community/vote/VoteEntity.java
 *
 * 投票实体：管理投票的创建、参与、结果统计
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vote {

    /**
     * 投票状态枚举
     * 1：未发布 2：已发布 3：已开始 4：已结束
     */
    public enum StatusEnum {
        UNPUBLISHED(1, "未发布"),
        PUBLISHED(2, "已发布"),
        STARTED(3, "已开始"),
        ENDED(4, "已结束");

        private final int code;
        private final String desc;

        StatusEnum(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static StatusEnum fromCode(int code) {
            for (StatusEnum status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
            return UNPUBLISHED;
        }
    }

    /**
     * 权限类型枚举
     * 0：不是所有人都有权限 1：所有人都有权限
     */
    public enum AuthTypeEnum {
        LIMITED(0, "指定用户"),
        ALL(1, "所有人");

        private final int code;
        private final String desc;

        AuthTypeEnum(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }
    }

    /**
     * 提交状态枚举
     * 0：没有提交过 1：提交过
     */
    public enum SubmitStateEnum {
        NOT_SUBMITTED(0, "未提交"),
        SUBMITTED(1, "已提交");

        private final int code;
        private final String desc;

        SubmitStateEnum(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }
    }

    /** 主键ID */
    private Long id;

    /** 投票标题 */
    private String title;

    /** 投票说明 */
    private String explain;

    /** 投票状态 */
    private Integer state;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 是否所有人都有权限：0-否 1-是 */
    private Integer authAllUser;

    /** 每日最大可投票次数 */
    private Integer everydayMaxNum;

    /** 创建人ID */
    private String createUser;

    /** 创建人名称 */
    private String createUserName;

    /** 创建人头像 */
    private String createUserPhoto;

    /** 提交状态 */
    private String submitState;

    /** 投票提交后显示的内容 */
    private String showContent;

    /** 关联的活动ID */
    private String activityId;

    /** 背景图片 */
    private String backgroundPhoto;

    /** 总投票人数 */
    private Integer userVotes;

    /** 每个选项的得票数 */
    private List<VoteOption> voteNums;

    /** 投票选项列表 */
    private List<VoteOption> voteList;

    /** 有权限访问的用户列表 */
    private List<Long> authUserIds;

    /** 创建人 */
    private String createBy;

    /** 更新人 */
    private String updateBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    private String delFlag;

    /** 备注 */
    private String remark;

    /** 租户编号 */
    private Long tenantId;
}
