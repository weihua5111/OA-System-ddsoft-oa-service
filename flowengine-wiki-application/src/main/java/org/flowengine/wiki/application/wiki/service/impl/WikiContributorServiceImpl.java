package org.flowengine.wiki.application.wiki.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.wiki.application.wiki.dto.WikiContributorDTO;
import org.flowengine.wiki.application.wiki.service.WikiContributorService;
import org.flowengine.wiki.domain.model.wiki.entity.WikiArticle;
import org.flowengine.wiki.domain.model.wiki.repository.WikiArticleRepository;
import org.flowengine.wiki.domain.model.wiki.repository.WikiFavoriteRepository;
import org.flowengine.wiki.domain.model.wiki.repository.WikiLikeRepository;
import org.flowengine.wiki.domain.model.wiki.repository.WikiVersionRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 贡献榜服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WikiContributorServiceImpl implements WikiContributorService {

    private final WikiArticleRepository articleRepository;
    private final WikiVersionRepository versionRepository;
    private final WikiLikeRepository likeRepository;
    private final WikiFavoriteRepository favoriteRepository;

    private static final int SCORE_PER_ENTRY = 10;
    private static final int SCORE_PER_EDIT = 2;
    private static final int SCORE_PER_LIKE = 1;
    private static final int SCORE_PER_FAVORITE = 1;

    @Override
    public List<WikiContributorDTO> getContributors(int pageNo, int pageSize) {
        List<WikiArticle> articles = articleRepository.findAll();
        Map<Long, WikiContributorDTO> contributorMap = new HashMap<>();

        articles.forEach(article -> {
            Long userId = article.getUserId();
            if (userId == null) return;

            WikiContributorDTO contributor = contributorMap.computeIfAbsent(userId, id -> {
                WikiContributorDTO dto = new WikiContributorDTO();
                dto.setUserId(userId);
                dto.setUserName(article.getUserName());
                dto.setUserPhoto(article.getUserPhoto());
                dto.setEntryCount(0L);
                dto.setEditCount(0L);
                dto.setTotalLikes(0L);
                dto.setTotalFavorites(0L);
                return dto;
            });

            contributor.setEntryCount(contributor.getEntryCount() + 1);
            contributor.setTotalLikes(contributor.getTotalLikes() + (long) (article.getLikeCount() != null ? article.getLikeCount() : 0));
            contributor.setTotalFavorites(contributor.getTotalFavorites() + (long) (article.getFavoriteCount() != null ? article.getFavoriteCount() : 0));
        });

        List<WikiContributorDTO> contributors = contributorMap.values().stream()
            .map(this::calculateScore)
            .sorted((a, b) -> Long.compare(b.getContributionScore(), a.getContributionScore()))
            .collect(Collectors.toList());

        for (int i = 0; i < contributors.size(); i++) {
            contributors.get(i).setRank(i + 1);
        }

        int start = (pageNo - 1) * pageSize;
        int end = Math.min(start + pageSize, contributors.size());
        if (start >= contributors.size()) {
            return Collections.emptyList();
        }

        return contributors.subList(start, end);
    }

    @Override
    public WikiContributorDTO getUserContribution(Long userId) {
        long entryCount = articleRepository.countByUserId(userId);
        long editCount = versionRepository.countByUserId(userId);

        WikiContributorDTO contributor = new WikiContributorDTO();
        contributor.setUserId(userId);
        contributor.setEntryCount(entryCount);
        contributor.setEditCount(editCount);
        contributor.setTotalLikes(0L);
        contributor.setTotalFavorites(0L);

        List<WikiArticle> articles = articleRepository.findByUserId(userId, 1, Integer.MAX_VALUE);
        long totalLikes = articles.stream()
            .filter(a -> a.getLikeCount() != null)
            .mapToLong(WikiArticle::getLikeCount)
            .sum();
        long totalFavorites = articles.stream()
            .filter(a -> a.getFavoriteCount() != null)
            .mapToLong(WikiArticle::getFavoriteCount)
            .sum();

        contributor.setTotalLikes(totalLikes);
        contributor.setTotalFavorites(totalFavorites);

        return calculateScore(contributor);
    }

    @Override
    public Integer getUserRank(Long userId) {
        List<WikiContributorDTO> contributors = getContributors(1, Integer.MAX_VALUE);
        for (WikiContributorDTO contributor : contributors) {
            if (userId.equals(contributor.getUserId())) {
                return contributor.getRank();
            }
        }
        return null;
    }

    @Override
    public Long calculateContributionScore(Long userId) {
        return getUserContribution(userId).getContributionScore();
    }

    private WikiContributorDTO calculateScore(WikiContributorDTO contributor) {
        long score = 0;
        score += contributor.getEntryCount() * SCORE_PER_ENTRY;
        score += contributor.getEditCount() * SCORE_PER_EDIT;
        score += contributor.getTotalLikes() * SCORE_PER_LIKE;
        score += contributor.getTotalFavorites() * SCORE_PER_FAVORITE;
        contributor.setContributionScore(score);
        return contributor;
    }
}
