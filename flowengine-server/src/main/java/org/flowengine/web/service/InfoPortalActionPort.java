package org.flowengine.web.service;

import java.util.Map;

/**
 * 信息门户 AI 原生执行层领域端口：门户文章查询/详情/发布的单一业务语义入口。
 *
 * <p>委派既有确定性应用服务 {@code InfoArticleService}（真实表 info_article），
 * 不直写业务表、不复制可见范围与审核规则、不吞异常。
 */
public interface InfoPortalActionPort {

    /** 门户文章分页列表（QUERY，queryType 固定 portal，可见范围由领域服务收敛）。 */
    Map<String, Object> listArticles(String keyword, String columnId, String classId,
                                     String readFlag, String collectFlag, String expiredFlag,
                                     Integer pageNo, Integer pageSize);

    /** 门户文章详情（QUERY，含当前用户点赞/收藏状态）。 */
    Map<String, Object> getArticleDetail(Long id);

    /** 发布文章（COMMAND，L2）：落 info_article，按领域服务规则初始审核状态。 */
    Map<String, Object> publishArticle(String articleTitle, String articleContent,
                                       String columnId, String classId, String description,
                                       String image, String keywords, String special,
                                       String bannerFlag, String needAudit, String requestKey);

    /** 编辑文章（COMMAND，L2）：委派 InfoArticleService.update，仅作者本人可改并重新进入审核。 */
    Map<String, Object> updateArticle(Long id, String articleTitle, String articleContent,
                                      String columnId, String classId, String description,
                                      String image, String keywords, String special,
                                      String bannerFlag, String needAudit, String requestKey);
}
