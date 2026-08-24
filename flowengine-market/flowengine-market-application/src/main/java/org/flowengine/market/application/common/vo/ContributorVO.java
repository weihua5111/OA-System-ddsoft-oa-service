package org.flowengine.market.application.common.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * ???VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContributorVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String userId;
    private String userName;
    private String avatar;
    private String module;
    private Integer wikiCount;
    private Integer answerCount;
    private Integer totalEdit;
    private Integer rank;
}
