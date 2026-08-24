package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文库文档实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_library_doc")
public class MarketLibraryDoc implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 文库ID */
    private String libraryId;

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
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;
}
