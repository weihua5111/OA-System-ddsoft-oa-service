package org.flowengine.wiki.application.wiki.dto;

import lombok.Data;

/**
 * 用户贡献统计DTO
 */
@Data
public class WikiContributorDTO {

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userPhoto;

    /** 贡献词条数 */
    private Long entryCount;

    /** 修改次数 */
    private Long editCount;

    /** 累计获赞数 */
    private Long totalLikes;

    /** 累计收藏数 */
    private Long totalFavorites;

    /** 贡献度积分 */
    private Long contributionScore;

    /** 排名 */
    private Integer rank;
}
