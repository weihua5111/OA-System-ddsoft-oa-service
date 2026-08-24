package org.flowengine.domain.model.vote.aggregate;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 20260417-投票计数项
 * 用于统计每个选项的得票情况
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoteCountItem {

    /** 选项索引 */
    private Integer optionIndex;

    /** 选项内容 */
    private String optionText;

    /** 得票数 */
    private Integer voteCount;

    /** 得票百分比 */
    private Double percentage;

    /** 是否是当前用户的选择 */
    private Boolean isSelected;
}