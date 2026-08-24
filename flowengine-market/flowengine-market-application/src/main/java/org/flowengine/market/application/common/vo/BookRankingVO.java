package org.flowengine.market.application.common.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * ????VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookRankingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String bookName;
    private String coverImage;
    private String author;
    private Integer readCount;
    private Integer downloadCount;
    private Integer rank;
}
