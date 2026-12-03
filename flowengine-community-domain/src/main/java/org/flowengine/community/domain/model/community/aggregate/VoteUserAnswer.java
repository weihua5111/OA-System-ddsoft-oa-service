package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** VoteUserAnswer（domain 模型，字段严格对齐 VoteUserAnswerPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoteUserAnswer {

    private Long id;
    private String voteId;
    private String voteListId;
    private String userId;
    private String userName;
    private LocalDateTime answerDate;
    private String tenantCode;
    private String delFlag;
}
