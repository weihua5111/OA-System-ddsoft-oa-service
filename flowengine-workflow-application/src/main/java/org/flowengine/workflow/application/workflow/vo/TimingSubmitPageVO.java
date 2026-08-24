package org.flowengine.workflow.application.workflow.vo;

import java.util.List;

/**
 * 定时提交分页VO
 */
public record TimingSubmitPageVO(
    List<TimingSubmitMyListVO> list,
    long total,
    int pageNum,
    int pageSize
) {}
