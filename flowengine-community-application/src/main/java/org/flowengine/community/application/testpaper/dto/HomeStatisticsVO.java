package org.flowengine.community.application.testpaper.dto;

/**
 * 首页统计VO
 *
 */
public record HomeStatisticsVO(
        Integer myCreated,
        Integer notSubmitted,
        Integer submitted
) {}
