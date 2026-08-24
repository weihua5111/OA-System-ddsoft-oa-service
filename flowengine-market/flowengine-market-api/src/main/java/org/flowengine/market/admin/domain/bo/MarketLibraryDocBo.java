package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 文库文档 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketLibraryDocBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 文库ID */
    @NotBlank(message = "文库ID不能为空")
    private String libraryId;

    /** 标题 */
    @NotBlank(message = "标题不能为空")
    private String title;

    /** 描述 */
    private String description;

    /** 文档类型: pdf/word/excel/ppt */
    @NotBlank(message = "文档类型不能为空")
    private String docType;

    /** 文件路径 */
    private String filePath;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 预览路径 */
    private String previewPath;

    /** 下载积分 */
    private Integer downloadPoints;

    /** 页数 */
    private Integer pageCount;

    /** 状态: 0-禁用 1-启用 */
    private Integer status;
}
