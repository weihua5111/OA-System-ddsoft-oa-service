package org.flowengine.newscollect.application.dto;

/**
 * DTO for news solution tab response
 */
public record NewsSolutionTabDTO(
    Long id,
    String tabName,
    String newsList,
    String newsCollects,
    Long parentId,
    Long newsSolutionId,
    Integer sort
) {}
