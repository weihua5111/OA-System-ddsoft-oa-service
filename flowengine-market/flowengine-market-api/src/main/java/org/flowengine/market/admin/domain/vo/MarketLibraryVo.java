package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文库 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketLibraryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 名称 */
    private String name;

    /** 描述 */
    private String description;

    /** 封面图 */
    private String coverImage;

    /** 文档数量 */
    private Integer docCount;

    /** 下载次数 */
    private Integer downloadCount;

    /** 模块ID */
    private String moduleId;

    /** 栏目ID */
    private String columnId;

    /** 分类ID */
    private String classId;

    /** 标签(逗号分隔) */
    private String tags;

    /** 状态: 0-禁用 1-启用 */
    private Integer status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
