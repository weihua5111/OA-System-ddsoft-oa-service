package org.flowengine.community.domain.model.testpaper.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 试卷仓库条目聚合根（题目）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
public class TestpaperWarehouseItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String warehouseId;
    private String questionId;
    private String questionName;
    private Integer questionType;
    private String rightAnswer;
    private String optionContent;
    private Integer score;
    private Integer difficulty;
    private Integer sort;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}