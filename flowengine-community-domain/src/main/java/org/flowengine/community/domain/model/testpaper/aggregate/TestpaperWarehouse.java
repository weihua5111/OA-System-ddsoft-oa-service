package org.flowengine.community.domain.model.testpaper.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 试卷仓库聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
public class TestpaperWarehouse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;
    private String description;
    private Integer authAllUser;
    private String authUserIds;
    private Integer questionCount;
    private Integer singleChoice;
    private Integer multipleChoice;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}