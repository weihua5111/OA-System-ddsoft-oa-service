package org.flowengine.wiki.application.wiki.service;

import org.flowengine.wiki.application.wiki.dto.WikiContributorDTO;

import java.util.List;

/**
 * 贡献榜服务接口
 */
public interface WikiContributorService {

    /**
     * 获取贡献榜列表
     */
    List<WikiContributorDTO> getContributors(int pageNo, int pageSize);

    /**
     * 获取用户贡献详情
     */
    WikiContributorDTO getUserContribution(Long userId);

    /**
     * 获取用户贡献排名
     */
    Integer getUserRank(Long userId);

    /**
     * 计算贡献度积分
     */
    Long calculateContributionScore(Long userId);
}
