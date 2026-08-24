package org.flowengine.library.api.application.dto;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 电子书创建DTO
 */
@Data
public class EbookCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 电子书ID（更新时使用） */
    private String id;

    /** 创建者（更新时传入） */
    private String createBy;

    /** 电子书名称 */
    @NotBlank(message = "电子书名称不能为空")
    private String name;

    /** 电子书编码 */
    @NotBlank(message = "电子书编码不能为空")
    private String code;

    /** 分类ID */
    private String categoryId;

    /** 封面图片 */
    private String coverImage;

    /** 作者 */
    private String author;

    /** 出版社 */
    private String publisher;

    /** ISBN */
    private String isbn;

    /** 描述 */
    private String description;

    /** 排序 */
    private Integer sort = 0;

    /** 状态(0-草稿 1-已发布) */
    @NotNull(message = "状态不能为空")
    private Integer status;

    /** 文件路径 */
    private String filePath;

    /** 文件大小 */
    private Long fileSize;

    /** 文件类型 */
    private String fileType;

    /** 权限类型(1-公开 2-私有 3-VIP) */
    @NotNull(message = "权限类型不能为空")
    private Integer permissionType = 1;

    /** 可见部门ID列表 */
    private List<Long> visibleDepts;

    /** 可见用户ID列表 */
    private List<Long> visibleUsers;

    /** 标签列表 */
    private List<String> tags;

    /** 备注 */
    private String remarks;
}
