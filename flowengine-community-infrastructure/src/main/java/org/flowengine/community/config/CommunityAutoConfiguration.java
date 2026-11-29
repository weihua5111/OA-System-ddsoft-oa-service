package org.flowengine.community.config;

import org.flowengine.community.infrastructure.community.repository.*;
import org.flowengine.community.infrastructure.oa.repository.*;
import org.flowengine.community.infrastructure.testpaper.repository.*;
import org.flowengine.community.domain.service.oa.*;
import org.flowengine.community.domain.service.testpaper.*;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

/**
 * 社区模块自动配置
 *
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.community.enabled=false 可禁用此模块</li>
 *   <li>默认启用 (matchIfMissing=true)</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-04-02
 */
@AutoConfiguration
@EnableConfigurationProperties(CommunityProperties.class)
@ConditionalOnProperty(
    prefix = "flowengine.community",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
@Import({
    // ========== Config 配置类（从 community-api 迁移至 infrastructure）==========
    CommunityRedisConfig.class,
    OaCaffeineConfig.class,
    CommunityCaffeineConfig.class,
    CommunityThreadPoolConfig.class,
    CommunityRateLimiterConfig.class,
    CommunityBloomFilterConfig.class,
    // 20261019 安全整改：CommunityVirtualThreadConfig 已删除（与 infrastructure 侧同名 bean 跨类撞名，
    // 实测从未产出 bean），此处 @Import 引用同步移除
    // ========== Service 基础服务类 ==========
    CommunityCacheService.class,
    CommunityDistributedLockService.class,
    CommunityIdempotentService.class,
    // ========== Community 子域仓储实现 ==========
    ArticleRepositoryImpl.class,
    CommentRepositoryImpl.class,
    CommunityUserRepositoryImpl.class,
    EbookRepositoryImpl.class,
    CommunityMessageRepositoryImpl.class,
    NoticeRepositoryImpl.class,
    NoticeRecordRepositoryImpl.class,
    QuestionnaireRepositoryImpl.class,
    QsExampaperRepositoryImpl.class,
    QsOptionRepositoryImpl.class,
    // 20261126：QsQuestionRepositoryImpl 已随旧问答（qs_*）链路删除，问答统一由 flowengine-answer 模块承载
    QsTypeRepositoryImpl.class,
    // OA 子域仓储实现
    CalendarEventRepositoryImpl.class,
    CalendarShareRepositoryImpl.class,
    // 20261117：会议子域（MeetingRepositoryImpl / MeetingAttendeeRepositoryImpl）已随会议模块去重删除，
    // 会议数据统一由 flowengine-admin-api 的 /fe/oameeting/* 读写
    // 20261128-chenweihua：旧项目管理（/fe/oa-c/project）已整体下线，随之下线
    // ProjectRepositoryImpl / ProjectMemberRepositoryImpl / ProjectTaskRepositoryImpl 三个仓储
    // 以及 ProjectQueryServiceImpl / ProjectCommandServiceImpl 两个领域服务。
    // 20261115：Knowledge 子域（文库/知识库，三前端零调用）已整体删除，
    // 原 KnowledgeAttachment/Category/ColumnRepositoryImpl 三个 @Import 一并移除
    // Testpaper 子域仓储实现
    TestpaperQuestionRepositoryImpl.class,
    TestpaperTemplateRepositoryImpl.class,
    TestpaperWarehouseRepositoryImpl.class,
    TestpaperWarehouseItemRepositoryImpl.class,
    // Domain Service 实现（解耦 Application 层对 Infrastructure 的直接依赖）
    OaCacheServiceImpl.class,
    // 20261115：KnowledgeColumnUserServiceImpl 已随 Knowledge 子域删除
    TestpaperUserAnswerServiceImpl.class,
})
public class CommunityAutoConfiguration {

}
