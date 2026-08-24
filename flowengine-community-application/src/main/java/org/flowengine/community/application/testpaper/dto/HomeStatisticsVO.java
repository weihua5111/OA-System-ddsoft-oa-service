package org.flowengine.community.application.testpaper.dto;

/**
 * 首页统计VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record HomeStatisticsVO(
        Integer myCreated,
        Integer notSubmitted,
        Integer submitted
) {}
