package org.flowengine.workflow.web.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 定时提交分页列表响应VO
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Schema(description = "定时提交分页列表响应")
public record TimingSubmitPageVO(
        @Schema(description = "列表数据")
        List<TimingSubmitMyListVO> list,

        @Schema(description = "总数")
        long total,

        @Schema(description = "当前页")
        int pageNum,

        @Schema(description = "每页大小")
        int pageSize
) {}
