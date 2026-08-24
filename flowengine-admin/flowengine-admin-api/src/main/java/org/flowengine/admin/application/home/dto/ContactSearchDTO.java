package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 通讯录搜索请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "通讯录搜索请求DTO")
public class ContactSearchDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "搜索关键字(姓名、手机号、工号)")
    private String keyword;

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "当前页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 20;
}
