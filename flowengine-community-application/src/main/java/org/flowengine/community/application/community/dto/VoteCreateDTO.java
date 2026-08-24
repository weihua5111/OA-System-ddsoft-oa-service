package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 投票创建/更新DTO
 * <p>
 * 对齐旧后台 VoteEntity 的 saveVote 方法逻辑：
 * - 创建时 id 为 null
 * - 更新时传入 id，Service 层会执行更新逻辑
 */
@Schema(description = "投票创建/更新")
public class VoteCreateDTO {

    /** 投票ID（更新时传入） */
    @Schema(description = "投票ID，更新时必填")
    private Long id;

    /** 投票标题 */
    @NotNull(message = "投票标题不能为空")
    @Schema(description = "投票标题")
    private String title;

    /** 投票说明 */
    @Schema(description = "投票说明")
    private String explainText;

    /** 开始时间 */
    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    /** 结束时间 */
    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    /** 是否所有人可参与：0否 1是 */
    @Schema(description = "是否所有人可参与：0否 1是")
    private Integer authAllUser;

    /** 每人每日最大投票数：0为不限制 */
    @Schema(description = "每人每日最大投票数")
    private Integer everydayMaxNum;

    /** 背景图片 */
    @Schema(description = "背景图片")
    private String backgroundPhoto;

    /** 关联活动ID */
    @Schema(description = "关联活动ID")
    private String activityId;

    /** 投票选项列表 */
    @NotNull(message = "投票选项不能为空")
    @Valid
    @Schema(description = "投票选项列表")
    private List<VoteItemDTO> items;

    public VoteCreateDTO() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getExplainText() {
        return explainText;
    }

    public void setExplainText(String explainText) {
        this.explainText = explainText;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public Integer getAuthAllUser() {
        return authAllUser;
    }

    public void setAuthAllUser(Integer authAllUser) {
        this.authAllUser = authAllUser;
    }

    public Integer getEverydayMaxNum() {
        return everydayMaxNum;
    }

    public void setEverydayMaxNum(Integer everydayMaxNum) {
        this.everydayMaxNum = everydayMaxNum;
    }

    public String getBackgroundPhoto() {
        return backgroundPhoto;
    }

    public void setBackgroundPhoto(String backgroundPhoto) {
        this.backgroundPhoto = backgroundPhoto;
    }

    public String getActivityId() {
        return activityId;
    }

    public void setActivityId(String activityId) {
        this.activityId = activityId;
    }

    public List<VoteItemDTO> getItems() {
        return items;
    }

    public void setItems(List<VoteItemDTO> items) {
        this.items = items;
    }

    /**
     * 投票选项DTO
     * <p>
     * 对齐旧后台 VoteListEntity 字段：
     * - choiceType: 单选/多选类型（radio=单选, checkbox=多选）
     * - minChoiceNum: 最少选择数
     * - maxChoiceNum: 最多选择数
     * - content: 选项内容列表（序列化字符串）
     * - itemContent: 选项富文本内容
     */
    @Schema(description = "投票选项")
    public static class VoteItemDTO {

        /** 选项ID（更新时传入） */
        @Schema(description = "选项ID，更新时传入")
        private Long id;

        /** 选项名称 */
        @NotNull(message = "选项名称不能为空")
        @Schema(description = "选项名称")
        private String itemName;

        /** 选项内容（富文本） */
        @Schema(description = "选项内容")
        private String itemContent;

        /** 排序 */
        @Schema(description = "排序")
        private Integer sort;

        /** 投票类型：radio=单选 checkbox=多选 */
        @Schema(description = "投票类型：radio=单选 checkbox=多选")
        private String choiceType;

        /** 最少选择数（多选时生效） */
        @Schema(description = "最少选择数")
        private Integer minChoiceNum;

        /** 最多选择数（多选时生效） */
        @Schema(description = "最多选择数")
        private Integer maxChoiceNum;

        public VoteItemDTO() {
            this.choiceType = "radio";
            this.minChoiceNum = 1;
            this.maxChoiceNum = 1;
            this.sort = 0;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getItemName() {
            return itemName;
        }

        public void setItemName(String itemName) {
            this.itemName = itemName;
        }

        public String getItemContent() {
            return itemContent;
        }

        public void setItemContent(String itemContent) {
            this.itemContent = itemContent;
        }

        public Integer getSort() {
            return sort;
        }

        public void setSort(Integer sort) {
            this.sort = sort;
        }

        public String getChoiceType() {
            return choiceType;
        }

        public void setChoiceType(String choiceType) {
            this.choiceType = choiceType;
        }

        public Integer getMinChoiceNum() {
            return minChoiceNum;
        }

        public void setMinChoiceNum(Integer minChoiceNum) {
            this.minChoiceNum = minChoiceNum;
        }

        public Integer getMaxChoiceNum() {
            return maxChoiceNum;
        }

        public void setMaxChoiceNum(Integer maxChoiceNum) {
            this.maxChoiceNum = maxChoiceNum;
        }
    }
}
