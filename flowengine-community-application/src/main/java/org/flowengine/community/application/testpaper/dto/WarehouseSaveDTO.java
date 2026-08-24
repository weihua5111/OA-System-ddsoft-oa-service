package org.flowengine.community.application.testpaper.dto;

/**
 * 题库保存DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record WarehouseSaveDTO(
        Long id,
        String name,
        String description,
        Integer authAllUser,
        java.util.List<java.util.Map<String, String>> authUsers,
        java.util.List<WarehouseQuestionDTO> questions,
        java.util.List<Long> deletedQuestionIds
) {
    /**
     * 题库题目DTO
     */
    public record WarehouseQuestionDTO(
            Long id,
            String questionName,
            Integer questionType,
            String rightAnswer,
            java.util.List<String> optionContent,
            Integer score,
            Integer sort
    ) {}
}
