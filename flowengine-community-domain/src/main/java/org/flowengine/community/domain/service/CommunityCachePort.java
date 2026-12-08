package org.flowengine.community.domain.service;

import java.util.List;
import java.util.Map;

/**
 * 社区通用缓存服务端口。
 *
 * 接口在领域层定义，实现留在基础设施层（依赖 Redis / Caffeine），
 * 应用层只依赖本接口，避免反向依赖基础设施模块。
 */
public interface CommunityCachePort {

    Map<String, Object> getArticleDetail(Long id);
    void setArticleDetail(Long id, Map<String, Object> data);
    void evictArticleDetail(Long id);
    List<Map<String, Object>> getArticleList(String keyword, Long columnId, int pageNo, int pageSize);
    void setArticleList(String keyword, Long columnId, int pageNo, int pageSize, List<Map<String, Object>> data);
    void evictArticleListCache();
    Map<String, Object> getQuestionDetail(Long id);
    void setQuestionDetail(Long id, Map<String, Object> data);
    void evictQuestionDetail(Long id);
    void evictQuestionListCache();
    Map<String, Object> getVoteDetail(Long id);
    void setVoteDetail(Long id, Map<String, Object> data);
    void evictVoteDetail(Long id);
    Map<String, Object> getActivityDetail(Long id);
    void setActivityDetail(Long id, Map<String, Object> data);
    void evictActivityDetail(Long id);
    void evictActivityDetail(String id);
    void evictActivityListCache();
    List<Map<String, Object>> getNoticeList(Long userId, int pageNo, int pageSize);
    void setNoticeList(Long userId, int pageNo, int pageSize, List<Map<String, Object>> data);
    void evictNoticeList(Long userId);
    Map<String, Object> getUserInfo(String userId);
    void setUserInfo(String userId, Map<String, Object> data);
    void evictUserInfo(String userId);
    void evictByPrefix(String prefix);
    Map<String, Object> getQuestionnaireListFromL1(String cacheKey);
    void setQuestionnaireListToL1(String cacheKey, Map<String, Object> data);
    Map<String, Object> getQuestionnaireListFromL2(String cacheKey);
    void setQuestionnaireListToL2(String cacheKey, Map<String, Object> data);
    Map<String, Object> getQuestionnaireDetailFromL1(Long id);
    void setQuestionnaireDetailToL1(Long id, Map<String, Object> data);
    Map<String, Object> getQuestionnaireDetailFromL2(Long id);
    void setQuestionnaireDetailToL2(Long id, Map<String, Object> data);
    void evictQuestionnaireDetail(Long id);
    void evictQuestionnaireListCache();
    Map<String, Object> getQuestionnaireStatisticsFromCache(String cacheKey);
    void setQuestionnaireStatisticsToCache(String cacheKey, Map<String, Object> data, int minutes);
    boolean existsInBloomFilter(String type, Long id);
    Map<String, Object> getEbookListFromL1(String cacheKey);
    void setEbookListToL1(String cacheKey, Map<String, Object> data);
    Map<String, Object> getEbookListFromL2(String cacheKey);
    void setEbookListToL2(String cacheKey, Map<String, Object> data);
    Map<String, Object> getEbookDetailFromL1(Long id);
    void setEbookDetailToL1(Long id, Map<String, Object> data);
    Map<String, Object> getEbookDetailFromL2(Long id);
    void setEbookDetailToL2(Long id, Map<String, Object> data);
    Map<String, Object> getChapterContentFromL1(Long chapterId);
    void setChapterContentToL1(Long chapterId, Map<String, Object> data);
    Map<String, Object> getChapterContentFromL2(Long chapterId);
    void setChapterContentToL2(Long chapterId, Map<String, Object> data);
    Map<String, Object> getEbookChapterListFromCache(String cacheKey);
    void setEbookChapterListToCache(String cacheKey, Map<String, Object> data, int minutes);
    Map<String, Object> getShelfFromL1(String cacheKey);
    void setShelfToL1(String cacheKey, Map<String, Object> data);
    void evictShelfFromL1(String cacheKey);
    List<Map<String, Object>> getFavoritesFromCache(String cacheKey);
    void setFavoritesToCache(String cacheKey, List<Map<String, Object>> data, int minutes);
    void evictFavoritesFromCache(String cacheKey);
    void evictEbookDetail(Long id);
    void evictEbookListCache();
    Map<String, Object> getWeiboListFromL1(String cacheKey);
    void setWeiboListToL1(String cacheKey, Map<String, Object> data);
    Map<String, Object> getWeiboListFromL2(String cacheKey);
    void setWeiboListToL2(String cacheKey, Map<String, Object> data);
    void evictWeiboListCache();
    Map<String, Object> getWeiboDetailFromL1(Long id);
    void setWeiboDetailToL1(Long id, Map<String, Object> data);
    Map<String, Object> getWeiboDetailFromL2(Long id);
    void setWeiboDetailToL2(Long id, Map<String, Object> data);
    void evictWeiboDetail(Long id);
    Boolean getFromL2Like(String likeKey);
    void setLikeToCache(String likeKey, Boolean liked);
    void removeLikeFromCache(String likeKey);
}
