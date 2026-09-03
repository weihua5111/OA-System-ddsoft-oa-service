package org.flowengine.domain.model.vote.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260417-投票选项聚合根
 * 迁移自 jeespring-community/vote/VoteListEntity.java
 *
 * 投票选项实体：管理单选/多选投票的选项
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoteOption {

    /**
     * 选择类型枚举
     * 1：单选 2：多选
     */
    public enum ChoiceTypeEnum {
        SINGLE(1, "单选"),
        MULTIPLE(2, "多选");

        private final int code;
        private final String desc;

        ChoiceTypeEnum(int code, String desc) {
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

    /** 投票ID（父ID） */
    private Long parentId;

    /** 选项标题/问题 */
    private String contentTitle;

    /** 选择类型：1-单选 2-多选 */
    private String choiceType;

    /** 多选时最少要选多少个 */
    private Integer minChoiceNum;

    /** 多选时最大可以选多少个 */
    private Integer maxChoiceNum;

    /** 提交状态 */
    private String submitState;

    /** 用户选择的答案（逗号分隔的选项索引） */
    private String answer;

    /** 选项内容列表（字符串格式，分隔符分隔） */
    private String contentStr;

    /** 选项列表（解析后的） */
    private List<String> content;

    /** 该选项的得票数统计 */
    private List<VoteCountItem> voteNums;

    /** 投票人数 */
    private Integer userVotes;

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

    /**
     * 将字符串格式转换为列表
     */
    public void contentStrToList() {
        if (contentStr == null || contentStr.isEmpty()) {
            content = List.of();
            return;
        }
        String[] split = contentStr.split("___");
        content = List.of(split);
    }

    /**
     * 将列表转换为字符串格式
     */
    public void contentListToStr() {
        if (content == null || content.isEmpty()) {
            contentStr = "";
            return;
        }
        contentStr = String.join("___", content);
    }
}
