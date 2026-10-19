package org.flowengine.app.web.domain.bo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 书签业务对象
 * <p>ignoreUnknown 保证前端多传字段时不报错。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "书签业务对象")
public class EcBookmarkBo extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID，更新时必填")
    private Long id;

    @NotBlank(message = "书签地址不能为空")
    @Size(max = 2000, message = "书签地址长度不能超过2000个字符")
    @Schema(description = "书签地址")
    private String url;

    @Size(max = 200, message = "书签标题长度不能超过200个字符")
    @Schema(description = "书签标题")
    private String title;

    @Schema(description = "排序号")
    private Integer sortNo;

    /** 前端 /newtab/** 传 pageNum */
    @Schema(description = "页码")
    private Integer pageNum;

    /** 前端 /system/** 传 pageNo，两套命名都接受 */
    @Schema(description = "页码（兼容命名）")
    private Integer pageNo;

    @Schema(description = "每页条数")
    private Integer pageSize;
}
