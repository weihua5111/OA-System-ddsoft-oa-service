package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 复盘记录。
 * 四个维度拆列而非一个长文本——学习库检索要按维度召回，
 * 塞进一个 text 里就只能全文模糊匹配，而模糊匹配查不出「哪些团队在『不足』里
 * 都写了跨部门协作不畅」这类结构化问题。
 */
@Data
@Accessors(chain = true)
public class FeOkrReview implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long cycleId;

    private Long objectiveId;

    private Long deptId;

    private String title;

    private String summary;

    /** 做得好 */
    private String goodPoints;

    /** 不足 */
    private String badPoints;

    /** 学到的 */
    private String learnings;

    /** 下季度改进动作 */
    private String nextActions;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    /** draft / submitted */
    private String status;

    /** 1 进入学习库全公司可见 */
    private String isShared;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================

    /** 可检索维度白名单（标题 + 四维）。概览 summary 只在全维度检索时参与。 */
    public static final List<String> SEARCHABLE_DIMENSIONS =
            List.of("title", "goodPoints", "badPoints", "learnings", "nextActions");

    /** 标题是人工识别入口，空白不可用。草稿与提交共用。 */
    public void requireTitle() {
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("复盘标题不能为空");
        }
    }

    /**
     * 提交时四个维度全部必填。缺「不足」的复盘对组织毫无价值——
     * 复盘的产出恰恰是「哪里没做好」以及「下季度怎么改」，只写成绩的那叫汇报。
     */
    public void requireCompleteDimensions() {
        if (StringUtils.isBlank(goodPoints)) {
            throw new ServiceException("复盘必须填写「做得好」的内容");
        }
        if (StringUtils.isBlank(badPoints)) {
            throw new ServiceException("复盘必须填写「不足」的内容");
        }
        if (StringUtils.isBlank(learnings)) {
            throw new ServiceException("复盘必须填写「学到的」内容");
        }
        if (StringUtils.isBlank(nextActions)) {
            throw new ServiceException("复盘必须填写「下季度改进动作」");
        }
    }

    /** 是否已提交。 */
    public boolean isSubmitted() {
        return "submitted".equals(status);
    }

    /**
     * 已提交的复盘不允许退回草稿——它可能已被别处引用，
     * 退稿会让引用方凭空指向一份「不存在」的复盘。
     */
    public void requireNotSubmitted() {
        if (isSubmitted()) {
            throw new ServiceException("复盘已提交，不能再改回草稿");
        }
    }

    /** 新建草稿缺省值：草稿态、不入学习库、未删除、作成时间。 */
    public void initForDraft() {
        this.status = "draft";
        this.isShared = "0";
        this.delFlag = "0";
        this.createTime = LocalDateTime.now();
    }

    /** 应用内容编辑：标题、概览、四维、归属。状态与共享标记不在此列。 */
    public void applyContentFrom(FeOkrReview patch) {
        this.title = patch.getTitle();
        this.summary = patch.getSummary();
        this.goodPoints = patch.getGoodPoints();
        this.badPoints = patch.getBadPoints();
        this.learnings = patch.getLearnings();
        this.nextActions = patch.getNextActions();
        this.objectiveId = patch.getObjectiveId();
        this.ownerId = patch.getOwnerId();
        this.deptId = patch.getDeptId();
    }

    /**
     * 提交落库缺省：状态 submitted、默认不入学习库（分享是显式决策，
     * 不能由提交顺带完成）、未删除、作成时间只补空。
     */
    public void markSubmitted() {
        this.status = "submitted";
        if (StringUtils.isBlank(isShared)) {
            this.isShared = "0";
        }
        this.delFlag = "0";
        if (createTime == null) {
            this.createTime = LocalDateTime.now();
        }
    }

    /** 更新路径的提交：内容覆盖 + 状态 submitted + 共享标记随入参。 */
    public void applySubmitFrom(FeOkrReview patch) {
        applyContentFrom(patch);
        this.status = "submitted";
        this.isShared = patch.getIsShared();
    }

    /**
     * 分享/取消分享到学习库：只有已提交的复盘能分享。
     * 取消分享不受状态约束（草稿态 isShared 本就是 0）。
     */
    public void applyShare(boolean shared) {
        if (shared && !isSubmitted()) {
            throw new ServiceException("复盘尚未提交，不能分享到学习库");
        }
        this.isShared = shared ? "1" : "0";
    }

    /**
     * 归一化维度名：非法或为空返回 null，表示「搜全部维度」。
     * 维度名非法时退化为全维度检索而不是报错——学习库是看板卡片，
     * 不该因为前端传错一个查询参数就整页报错。
     */
    public static String normalizeDimension(String dimension) {
        if (StringUtils.isBlank(dimension)) {
            return null;
        }
        String d = dimension.trim();
        return SEARCHABLE_DIMENSIONS.contains(d) ? d : null;
    }

    /** 按维度取文本；未知维度返回 null。 */
    public String textOfDimension(String dimension) {
        return switch (dimension) {
            case "title" -> title;
            case "goodPoints" -> goodPoints;
            case "badPoints" -> badPoints;
            case "learnings" -> learnings;
            case "nextActions" -> nextActions;
            default -> null;
        };
    }

    /**
     * 是否命中检索词。朴素包含而非正则/分词——中文分词要引第三方库
     * 且带来「为什么这个词搜不到」的不可预期性。dim 为 null 搜全维度（含概览）。
     */
    public boolean matches(String needle, String dim) {
        if (dim == null) {
            for (String field : SEARCHABLE_DIMENSIONS) {
                if (contains(textOfDimension(field), needle)) {
                    return true;
                }
            }
            return contains(summary, needle);
        }
        return contains(textOfDimension(dim), needle);
    }

    private static boolean contains(String source, String needle) {
        return source != null && source.contains(needle);
    }
}
