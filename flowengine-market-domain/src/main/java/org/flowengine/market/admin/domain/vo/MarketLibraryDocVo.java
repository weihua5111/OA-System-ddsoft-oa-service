package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文库文档 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketLibraryDocVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 文库ID */
    private String libraryId;

    /** 文库名称 */
    private String libraryName;

    /** 标题 */
    private String title;

    /** 描述 */
    private String description;

    /** 文档类型: pdf/word/excel/ppt */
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

    /** 下载次数 */
    private Integer downloadCount;

    /** 预览次数 */
    private Integer previewCount;

    /** 上传用户ID */
    private Long userId;

    /** 上传用户名 */
    private String userName;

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
