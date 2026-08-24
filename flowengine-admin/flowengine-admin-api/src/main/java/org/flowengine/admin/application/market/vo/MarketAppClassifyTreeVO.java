package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 应用市场-分类树VO
 *
 * @author 陈伟华
 */
@Data
public class MarketAppClassifyTreeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long parentId;

    private String name;

    private String code;

    private String icon;

    private Integer sort;

    private String status;

    private String remark;

    private List<MarketAppClassifyTreeVO> children;
}
