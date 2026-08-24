package org.flowengine.admin.application.oa.project.dto;

/**
 * 排行榜查询参数DTO (JDK 25 record)
 * 使用record定义不可变查询参数对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record RankingQuery(
        /** 排行榜类型: week/month/year (周/月/年排行榜) */
        String type,
        /** 排行榜类别: task/workflow/comprehensive */
        String category,
        /** 页码 */
        Integer pageNum,
        /** 每页大小 */
        Integer pageSize
) {
    /**
     * 默认构造器，提供默认值
     */
    public RankingQuery {
        if (pageNum == null || pageNum < 1) {
            pageNum = 1;
        }
        if (pageSize == null || pageSize < 1) {
            pageSize = 10;
        }
        if (type == null) {
            type = "month";
        }
        if (category == null) {
            category = "comprehensive";
        }
    }

    /**
     * 创建查询参数
     */
    public static RankingQuery of(String type, String category, Integer pageNum, Integer pageSize) {
        return new RankingQuery(type, category, pageNum, pageSize);
    }

    /**
     * 获取类型描述
     */
    public String getTypeDesc() {
        return switch (type) {
            case "week" -> "本周";
            case "year" -> "本年";
            default -> "本月";
        };
    }
}
