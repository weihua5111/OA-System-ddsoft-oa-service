package org.flowengine.workflow.domain.workflow.vo;

/**
 * 分类统计VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public record CategoryStatVO(
    /** 分类ID */
    Long categoryId,
    /** 分类名称 */
    String categoryName,
    /** 实例数量 */
    Long instCount,
    /** 已办数量 */
    Long dealCount,
    /** 请求数量 */
    Long applyCount,
    /** 部署数量 */
    Long deployCount
) {
    /**
     * 创建统计
     */
    public static CategoryStatVO of(Long categoryId, String categoryName) {
        return new CategoryStatVO(categoryId, categoryName, 0L, 0L, 0L, 0L);
    }

    /**
     * 设置实例数量
     */
    public CategoryStatVO withInstCount(Long instCount) {
        return new CategoryStatVO(this.categoryId, this.categoryName, instCount, this.dealCount, this.applyCount, this.deployCount);
    }

    /**
     * 设置已办数量
     */
    public CategoryStatVO withDealCount(Long dealCount) {
        return new CategoryStatVO(this.categoryId, this.categoryName, this.instCount, dealCount, this.applyCount, this.deployCount);
    }
}
