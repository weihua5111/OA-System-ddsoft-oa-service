package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** VoteList（domain 模型，字段严格对齐 VoteListPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoteList {

    private Long id;
    private String voteId;
    private String itemName;
    private String itemContent;
    private String choiceType;
    private Integer minChoiceNum;
    private Integer maxChoiceNum;
    private String contentStr;
    private Integer voteCount;
    private Integer sort;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
