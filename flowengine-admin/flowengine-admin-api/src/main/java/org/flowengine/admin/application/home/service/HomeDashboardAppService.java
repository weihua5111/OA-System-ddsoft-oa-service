package org.flowengine.admin.application.home.service;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.*;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 首页面板综合服务
 * 整合用户信息、快捷应用、流程、消息、新闻公告、日历日程、会议、通讯录、考勤、任务等模块
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class HomeDashboardAppService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // 20260723-新增：直接注入 fe_wf_subscribe_notify 的 mapper。
    // 让 /fe/message/list 走真实数据，三渠道已读互通。
    private final org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeNotifyMapper
            subscribeNotifyMapper;

    // ==================== 用户信息模块 ====================

    /**
     * 获取当前用户信息
     */
    public UserInfoDTO getUserInfo() {
        Long userId = LoginHelper.getUserId();
        log.info("获取当前用户信息: userId={}", userId);

        UserInfoDTO dto = new UserInfoDTO();
        dto.setUserId(userId != null ? userId : 1L);
        dto.setUsername(LoginHelper.getUsername() != null ? LoginHelper.getUsername() : "admin");
        dto.setNickName(LoginHelper.getNickName() != null ? LoginHelper.getNickName() : "管理员");
        dto.setRealName("系统管理员");
        dto.setPhone("13800138000");
        dto.setEmail("admin@example.com");
        dto.setAvatar("/static/avatar/default.jpg");
        dto.setDeptId(LoginHelper.getDeptId() != null ? LoginHelper.getDeptId() : 100L);
        dto.setDeptName("技术部");
        dto.setPost("高级工程师");
        dto.setRoleName("超级管理员");

        return dto;
    }

    /**
     * 获取用户详细资料
     */
    public UserProfileDTO getUserProfile() {
        Long userId = LoginHelper.getUserId();
        log.info("获取用户详细资料: userId={}", userId);

        UserProfileDTO dto = new UserProfileDTO();
        dto.setUserId(userId != null ? userId : 1L);
        dto.setUsername("admin");
        dto.setNickName("管理员");
        dto.setRealName("系统管理员");
        dto.setPhone("13800138000");
        dto.setEmail("admin@example.com");
        dto.setAvatar("/static/avatar/default.jpg");
        dto.setSex(1);
        dto.setBirthday("1990-01-01");
        dto.setDeptId(100L);
        dto.setDeptName("技术部");
        dto.setPost("高级工程师");
        dto.setRoles(List.of("超级管理员", "普通用户"));
        dto.setJoinDate("2020-01-01");
        dto.setRemark("这是一个勤奋的开发者");
        dto.setLoginIp("127.0.0.1");
        dto.setLoginDate(LocalDateTime.now().format(DATE_FORMATTER));

        return dto;
    }

    // ==================== 快捷应用模块 ====================

    /**
     * 获取快捷应用列表
     */
    public List<QuickAppDTO> getQuickAppList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取快捷应用列表: userId={}", userId);

        List<QuickAppDTO> apps = new ArrayList<>();

        QuickAppDTO app1 = new QuickAppDTO();
        app1.setId(1L);
        app1.setAppName("审批中心");
        app1.setIcon("approval");
        app1.setAppCode("approval");
        app1.setRoutePath("/approval");
        app1.setOrderNum(1);
        app1.setStatus("1");
        apps.add(app1);

        QuickAppDTO app2 = new QuickAppDTO();
        app2.setId(2L);
        app2.setAppName("考勤打卡");
        app2.setIcon("checkin");
        app2.setAppCode("checkin");
        app2.setRoutePath("/checkin");
        app2.setOrderNum(2);
        app2.setStatus("1");
        apps.add(app2);

        QuickAppDTO app3 = new QuickAppDTO();
        app3.setId(3L);
        app3.setAppName("日程管理");
        app3.setIcon("calendar");
        app3.setAppCode("calendar");
        app3.setRoutePath("/calendar");
        app3.setOrderNum(3);
        app3.setStatus("1");
        apps.add(app3);

        QuickAppDTO app4 = new QuickAppDTO();
        app4.setId(4L);
        app4.setAppName("新闻公告");
        app4.setIcon("news");
        app4.setAppCode("news");
        app4.setRoutePath("/news");
        app4.setOrderNum(4);
        app4.setStatus("1");
        apps.add(app4);

        QuickAppDTO app5 = new QuickAppDTO();
        app5.setId(5L);
        app5.setAppName("通讯录");
        app5.setIcon("contact");
        app5.setAppCode("contact");
        app5.setRoutePath("/contact");
        app5.setOrderNum(5);
        app5.setStatus("1");
        apps.add(app5);

        QuickAppDTO app6 = new QuickAppDTO();
        app6.setId(6L);
        app6.setAppName("会议管理");
        app6.setIcon("meeting");
        app6.setAppCode("meeting");
        app6.setRoutePath("/meeting");
        app6.setOrderNum(6);
        app6.setStatus("1");
        apps.add(app6);

        QuickAppDTO app7 = new QuickAppDTO();
        app7.setId(7L);
        app7.setAppName("任务管理");
        app7.setIcon("task");
        app7.setAppCode("task");
        app7.setRoutePath("/task");
        app7.setOrderNum(7);
        app7.setStatus("1");
        apps.add(app7);

        QuickAppDTO app8 = new QuickAppDTO();
        app8.setId(8L);
        app8.setAppName("数据报表");
        app8.setIcon("report");
        app8.setAppCode("report");
        app8.setRoutePath("/report");
        app8.setOrderNum(8);
        app8.setStatus("1");
        apps.add(app8);

        return apps;
    }

    /**
     * 保存快捷应用配置
     */
    public boolean saveQuickAppConfig(SaveQuickAppRequest request) {
        Long userId = LoginHelper.getUserId();
        log.info("保存快捷应用配置: userId={}, appIds={}", userId, request.getAppIds());
        // TODO: 实际业务逻辑，保存用户快捷应用到数据库
        return true;
    }

    // ==================== 流程模块 ====================

    /**
     * 获取可启动流程列表
     */
    public List<FlowDefinitionDTO> getFlowDefinitionList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取可启动流程列表: userId={}", userId);

        List<FlowDefinitionDTO> definitions = new ArrayList<>();

        FlowDefinitionDTO def1 = new FlowDefinitionDTO();
        def1.setProcessDefinitionId("expense-001");
        def1.setProcessDefinitionKey("expense");
        def1.setProcessDefinitionName("费用报销流程");
        def1.setVersion(1);
        def1.setCategory("财务类");
        def1.setDescription("员工费用报销审批流程");
        def1.setIcon("expense");
        def1.setSuspensionState("0");
        def1.setDeploymentTime(LocalDateTime.now().minusDays(30).format(DATE_FORMATTER));
        def1.setFormKey("expense_form");
        definitions.add(def1);

        FlowDefinitionDTO def2 = new FlowDefinitionDTO();
        def2.setProcessDefinitionId("leave-001");
        def2.setProcessDefinitionKey("leave");
        def2.setProcessDefinitionName("请假申请流程");
        def2.setVersion(1);
        def2.setCategory("人事类");
        def2.setDescription("员工请假申请审批流程");
        def2.setIcon("leave");
        def2.setSuspensionState("0");
        def2.setDeploymentTime(LocalDateTime.now().minusDays(25).format(DATE_FORMATTER));
        def2.setFormKey("leave_form");
        definitions.add(def2);

        FlowDefinitionDTO def3 = new FlowDefinitionDTO();
        def3.setProcessDefinitionId("purchase-001");
        def3.setProcessDefinitionKey("purchase");
        def3.setProcessDefinitionName("采购申请流程");
        def3.setVersion(1);
        def3.setCategory("采购类");
        def3.setDescription("办公用品采购申请流程");
        def3.setIcon("purchase");
        def3.setSuspensionState("0");
        def3.setDeploymentTime(LocalDateTime.now().minusDays(20).format(DATE_FORMATTER));
        def3.setFormKey("purchase_form");
        definitions.add(def3);

        FlowDefinitionDTO def4 = new FlowDefinitionDTO();
        def4.setProcessDefinitionId("overtime-001");
        def4.setProcessDefinitionKey("overtime");
        def4.setProcessDefinitionName("加班申请流程");
        def4.setVersion(1);
        def4.setCategory("人事类");
        def4.setDescription("员工加班申请审批流程");
        def4.setIcon("overtime");
        def4.setSuspensionState("0");
        def4.setDeploymentTime(LocalDateTime.now().minusDays(15).format(DATE_FORMATTER));
        def4.setFormKey("overtime_form");
        definitions.add(def4);

        FlowDefinitionDTO def5 = new FlowDefinitionDTO();
        def5.setProcessDefinitionId("travel-001");
        def5.setProcessDefinitionKey("travel");
        def5.setProcessDefinitionName("出差申请流程");
        def5.setVersion(1);
        def5.setCategory("出差类");
        def5.setDescription("员工出差申请审批流程");
        def5.setIcon("travel");
        def5.setSuspensionState("0");
        def5.setDeploymentTime(LocalDateTime.now().minusDays(10).format(DATE_FORMATTER));
        def5.setFormKey("travel_form");
        definitions.add(def5);

        return definitions;
    }

    /**
     * 启动流程
     */
    public String startFlow(FlowStartRequest request) {
        Long userId = LoginHelper.getUserId();
        log.info("启动流程: userId={}, processKey={}", userId, request.getProcessDefinitionKey());

        // TODO: 实际业务逻辑，调用Flowable引擎启动流程
        String processInstanceId = "PI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("流程启动成功: processInstanceId={}", processInstanceId);
        return processInstanceId;
    }

    /**
     * 获取流程统计数据
     */
    public FlowReportDTO getFlowReport() {
        Long userId = LoginHelper.getUserId();
        log.info("获取流程统计数据: userId={}", userId);

        FlowReportDTO report = new FlowReportDTO();
        report.setTodoCount(5);
        report.setDoneCount(23);
        report.setMyStartCount(15);
        report.setArchivedCount(18);
        report.setOnTimeCount(20);
        report.setOverdueCount(3);
        report.setOnTimeRate(87.0);
        report.setAvgProcessHours(4.5);

        List<FlowReportDTO.CategoryStatDTO> categoryStats = new ArrayList<>();
        FlowReportDTO.CategoryStatDTO stat1 = new FlowReportDTO.CategoryStatDTO();
        stat1.setCategoryName("请假流程");
        stat1.setCount(10);
        stat1.setPercentage(40.0);
        categoryStats.add(stat1);

        FlowReportDTO.CategoryStatDTO stat2 = new FlowReportDTO.CategoryStatDTO();
        stat2.setCategoryName("报销流程");
        stat2.setCount(8);
        stat2.setPercentage(32.0);
        categoryStats.add(stat2);

        FlowReportDTO.CategoryStatDTO stat3 = new FlowReportDTO.CategoryStatDTO();
        stat3.setCategoryName("采购流程");
        stat3.setCount(5);
        stat3.setPercentage(20.0);
        categoryStats.add(stat3);

        FlowReportDTO.CategoryStatDTO stat4 = new FlowReportDTO.CategoryStatDTO();
        stat4.setCategoryName("其他流程");
        stat4.setCount(2);
        stat4.setPercentage(8.0);
        categoryStats.add(stat4);

        report.setCategoryStats(categoryStats);

        return report;
    }

    // ==================== 消息模块 ====================

    /**
     * 获取消息列表
     *
     * <p>20260723-改造：从 fe_wf_subscribe_notify 表读真实数据，三渠道共用。</p>
     */
    public List<MessageDTO> getMessageList() {
        return getMessageList(null, 1, 100);
    }

    public List<MessageDTO> getMessageList(String readFlag, int pageNo, int pageSize) {
        return getMessageList(readFlag, null, null, pageNo, pageSize);
    }

    /**
     * 按 moduleCode + functionCode 过滤的消息列表
     *
     * 前端各 tab 参数对照：
     *   - 全部 / 未读 / 已读：        无 moduleCode/functionCode，纯 readFlag 过滤
     *   - 业务待办（flowTodo）：     moduleCode=01, functionCode=201  → eventType in ('WORKFLOW_TODO','URGE','STATUS_CHANGE')
     *   - 抄送（carbonCopy）：        functionCode=204  → eventType='CC' 或类似
     *   - 系统（system）：           moduleCode=9999  → 无对应数据（占位 tab）
     *
     * 如果数据库无数据，直接返回空列表，不再兜底 mock。
     */
    public List<MessageDTO> getMessageList(String readFlag, String moduleCode, String functionCode, int pageNo, int pageSize) {
        String userId = LoginHelper.getUserIdStr();
        log.info("获取消息列表: userId={}, readFlag={}, moduleCode={}, functionCode={}, pageNo={}, pageSize={}",
                userId, readFlag, moduleCode, functionCode, pageNo, pageSize);

        List<MessageDTO> messages = new ArrayList<>();

        try {
            // R3-030：pageSize 夹紧到 [1,100]，避免超大值拉大结果集
            int safePageSize = Math.min(Math.max(pageSize, 1), 100);
            int offset = Math.max(0, (pageNo - 1) * safePageSize);
            var query = com.baomidou.mybatisplus.core.toolkit.Wrappers
                    .<org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO>lambdaQuery()
                    .eq(org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO::getUserId, userId)
                    .eq(org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO::getDelFlag, 0)
                    .orderByDesc(org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO::getCreateTime)
                    .last("LIMIT " + safePageSize + " OFFSET " + offset);

            if (readFlag != null && !readFlag.isBlank()) {
                String readStatus = "1".equals(readFlag) ? "READ" : "UNREAD";
                query.eq(org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO::getReadStatus, readStatus);
            }

            // 20260804-新增：moduleCode + functionCode 过滤（通过 eventType 实现）
            // eventType 值见 NotifyEventType 枚举（fe_wf_subscribe_notify.event_type 列存储的字符串）
            if (functionCode != null && !functionCode.isBlank()) {
                // 业务待办（functionCode=201）：WORKFLOW_TODO / URGE / STATUS_CHANGE
                if ("201".equals(functionCode)) {
                    query.in(
                            org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO::getEventType,
                            "WORKFLOW_TODO", "URGE", "STATUS_CHANGE"
                    );
                }
                // 抄送（functionCode=204）：NotifyEventType.CARBON_COPY
                else if ("204".equals(functionCode)) {
                    query.eq(org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO::getEventType, "CARBON_COPY");
                }
            }

            var list = subscribeNotifyMapper.selectList(query);
            for (var po : list) {
                MessageDTO dto = new MessageDTO();
                String notifyId = po.getNotifyId();
                Long id = null;
                try { id = notifyId == null ? null : Long.parseLong(notifyId); } catch (NumberFormatException ignore) {}
                dto.setId(id);
                dto.setTitle(po.getTitle());
                dto.setContent(po.getContent());
                String eventType = po.getEventType();
                if ("WORKFLOW_TODO".equals(eventType) || "URGE".equals(eventType) || "STATUS_CHANGE".equals(eventType)) {
                    dto.setMsgType(2);
                    dto.setMsgTypeName("流程通知");
                } else {
                    dto.setMsgType(1);
                    dto.setMsgTypeName("系统通知");
                }
                dto.setReadFlag("READ".equals(po.getReadStatus()) ? "1" : "0");
                dto.setSendTime(po.getSendTime() != null ? po.getSendTime().toString() : po.getCreateTime().toString());
                dto.setBusinessId(po.getInstId());
                dto.setBusinessType("workflow");
                dto.setPriority(1);
                dto.setReceiverId(LoginHelper.getUserId());
                dto.setSenderName("系统");
                messages.add(dto);
            }
        } catch (Exception e) {
            log.warn("从 fe_wf_subscribe_notify 读消息列表失败,降级为空: {}", e.getMessage());
        }

        // 20260804-删除 mock 假数据兜底：有数据就展示，无数据就显示空列表
        return messages;
    }

    /**
     * 获取未读消息数量
     *
     * <p>20260723-改造：从 fe_wf_subscribe_notify 表读真实数据。</p>
     */
    public UnreadCountDTO getUnreadCount() {
        String userId = LoginHelper.getUserIdStr();
        log.info("获取未读消息数量: userId={}", userId);

        long unread = 0;
        try {
            unread = subscribeNotifyMapper.countUnreadByUserId(userId);
        } catch (Exception e) {
            log.warn("读未读数失败: {}", e.getMessage());
        }
        UnreadCountDTO dto = new UnreadCountDTO();
        dto.setTotalCount((int) unread);
        dto.setFlowCount((int) unread);
        dto.setSystemCount(0);
        dto.setTaskCount(0);
        dto.setMeetingCount(0);
        dto.setNewsCount(0);
        return dto;
    }

    /**
     * 标记消息已读（与 /notification/read 共用同一个 mapper）。
     *
     * <p>20260723-改造：直接调 notifyMapper.markAsRead(String)，三渠道共用同一条记录。</p>
     *
     * <p>20261019-安全加固（SEC-02-03）：本方法原先取到了 {@code userId} 却<b>只传给了日志</b>，
     * SQL 的 WHERE 里没有它 ⇒ 任意登录用户拿他人 notifyId 即可把别人的消息改成已读
     * （「变量算了没消费」的典型形态：grep 得到 userId 就以为做了归属校验）。
     * 现把 userId 真正传给 mapper，由 SQL 的 {@code AND user_id = #{userId}} 兜住归属。
     *
     * <p>同时修正 {@code return rows >= 0} —— 该表达式<b>恒为 true</b>
     * （任何非负影响行数都满足，含 0），所以无论 id 是否存在、是否属于本人，
     * 接口一律回「成功」。改为 {@code rows > 0} 后，
     * 越权/不存在才会如实回失败，调用方也才能感知。
     */
    public boolean markMessageRead(Long messageId) {
        String userId = LoginHelper.getUserIdStr();
        log.info("标记消息已读: userId={}, messageId={}", userId, messageId);
        if (messageId == null) {
            return false;
        }
        if (userId == null || userId.isBlank()) {
            log.warn("标记已读失败: 无法识别当前登录用户");
            return false;
        }
        try {
            // 三渠道共用一个 notifyId：站内列表 / 消息中心 / WebSocket 弹窗点开后都是同一条
            int rows = subscribeNotifyMapper.markAsRead(String.valueOf(messageId), userId);
            if (rows == 0) {
                log.warn("标记已读未命中（消息不存在或不属于当前用户）: userId={}, messageId={}", userId, messageId);
            }
            return rows > 0;
        } catch (Exception e) {
            log.error("标记已读失败: {}", e.getMessage(), e);
            return false;
        }
    }

    // ==================== 新闻公告模块 ====================

    /**
     * 获取新闻列表
     */
    public List<NewsDTO> getNewsList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取新闻列表: userId={}", userId);

        List<NewsDTO> newsList = new ArrayList<>();

        NewsDTO news1 = new NewsDTO();
        news1.setId(1L);
        news1.setTitle("公司年度总结大会圆满落幕");
        news1.setCoverImage("/static/news/1.jpg");
        news1.setSummary("2025年度总结大会于上周五在公司礼堂顺利召开...");
        news1.setAuthor("行政部");
        news1.setSource("公司内部");
        news1.setCategoryId(1L);
        news1.setCategoryName("公司动态");
        news1.setTags("年度总结,大会");
        news1.setViewCount(256);
        news1.setLikeCount(45);
        news1.setIsTop("1");
        news1.setIsRecommend("1");
        news1.setPublishTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        news1.setCreateTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        newsList.add(news1);

        NewsDTO news2 = new NewsDTO();
        news2.setId(2L);
        news2.setTitle("新产品发布会预告");
        news2.setCoverImage("/static/news/2.jpg");
        news2.setSummary("公司将于下月举办新产品发布会，届时将展示最新研发成果...");
        news2.setAuthor("市场部");
        news2.setSource("公司内部");
        news2.setCategoryId(2L);
        news2.setCategoryName("产品动态");
        news2.setTags("产品,发布");
        news2.setViewCount(189);
        news2.setLikeCount(32);
        news2.setIsTop("0");
        news2.setIsRecommend("1");
        news2.setPublishTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        news2.setCreateTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        newsList.add(news2);

        NewsDTO news3 = new NewsDTO();
        news3.setId(3L);
        news3.setTitle("技术培训课程开放报名");
        news3.setCoverImage("/static/news/3.jpg");
        news3.setSummary("为提升员工技术能力，人力资源部组织系列技术培训课程...");
        news3.setAuthor("人力资源部");
        news3.setSource("公司内部");
        news3.setCategoryId(3L);
        news3.setCategoryName("培训通知");
        news3.setTags("培训,技术");
        news3.setViewCount(156);
        news3.setLikeCount(28);
        news3.setIsTop("0");
        news3.setIsRecommend("0");
        news3.setPublishTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        news3.setCreateTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        newsList.add(news3);

        return newsList;
    }

    /**
     * 获取新闻详情
     */
    public NewsDTO getNewsDetail(Long newsId) {
        Long userId = LoginHelper.getUserId();
        log.info("获取新闻详情: userId={}, newsId={}", userId, newsId);

        NewsDTO news = new NewsDTO();
        news.setId(newsId);
        news.setTitle("公司年度总结大会圆满落幕");
        news.setCoverImage("/static/news/1.jpg");
        news.setSummary("2025年度总结大会于上周五在公司礼堂顺利召开...");
        news.setContent("""
                <p>2025年度总结大会于上周五在公司礼堂顺利召开。</p>
                <p>大会回顾了过去一年的工作成果，表彰了优秀员工，并对新一年的工作进行了部署。</p>
                <p>会议上，CEO发表了重要讲话，回顾了公司的发展历程，肯定了全体员工的努力付出。</p>
                """);
        news.setAuthor("行政部");
        news.setSource("公司内部");
        news.setCategoryId(1L);
        news.setCategoryName("公司动态");
        news.setTags("年度总结,大会");
        news.setViewCount(256);
        news.setLikeCount(45);
        news.setIsTop("1");
        news.setIsRecommend("1");
        news.setPublishTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        news.setCreateTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));

        return news;
    }

    /**
     * 获取公告列表
     */
    public List<NoticeDTO> getNoticeList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取公告列表: userId={}", userId);

        List<NoticeDTO> notices = new ArrayList<>();

        NoticeDTO notice1 = new NoticeDTO();
        notice1.setId(1L);
        notice1.setTitle("关于2025年春节放假安排的通知");
        notice1.setContent("根据国家法定节假日规定，现将2025年春节放假安排通知如下...");
        notice1.setNoticeType(2);
        notice1.setNoticeTypeName("公告");
        notice1.setPublisher("行政部");
        notice1.setDeptName("行政部");
        notice1.setPriority(2);
        notice1.setIsTop("1");
        notice1.setIsWithdraw("0");
        notice1.setEffectiveTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        notice1.setExpiryTime(LocalDateTime.now().plusDays(30).format(DATE_FORMATTER));
        notice1.setPublishTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        notice1.setCreateTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        notices.add(notice1);

        NoticeDTO notice2 = new NoticeDTO();
        notice2.setId(2L);
        notice2.setTitle("系统升级维护通知");
        notice2.setContent("系统将于本周日凌晨2:00-6:00进行例行维护...");
        notice2.setNoticeType(1);
        notice2.setNoticeTypeName("通知");
        notice2.setPublisher("技术部");
        notice2.setDeptName("技术部");
        notice2.setPriority(1);
        notice2.setIsTop("1");
        notice2.setIsWithdraw("0");
        notice2.setEffectiveTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        notice2.setExpiryTime(LocalDateTime.now().plusDays(7).format(DATE_FORMATTER));
        notice2.setPublishTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        notice2.setCreateTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        notices.add(notice2);

        NoticeDTO notice3 = new NoticeDTO();
        notice3.setId(3L);
        notice3.setTitle("考勤制度调整通知");
        notice3.setContent("为规范公司考勤管理，现对考勤制度进行部分调整...");
        notice3.setNoticeType(1);
        notice3.setNoticeTypeName("通知");
        notice3.setPublisher("人力资源部");
        notice3.setDeptName("人力资源部");
        notice3.setPriority(0);
        notice3.setIsTop("0");
        notice3.setIsWithdraw("0");
        notice3.setEffectiveTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        notice3.setPublishTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        notice3.setCreateTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        notices.add(notice3);

        return notices;
    }

    // ==================== 日历日程模块 ====================

    /**
     * 获取日程事件列表
     */
    public List<CalendarEventDTO> getCalendarEvents(Integer year, Integer month) {
        Long userId = LoginHelper.getUserId();
        log.info("获取日程事件列表: userId={}, year={}, month={}", userId, year, month);

        List<CalendarEventDTO> events = new ArrayList<>();
        LocalDate today = LocalDate.now();

        CalendarEventDTO event1 = new CalendarEventDTO();
        event1.setId("EVT-001");
        event1.setTitle("产品评审会议");
        event1.setStartTime(today.atTime(10, 0).format(DATE_FORMATTER));
        event1.setEndTime(today.atTime(11, 30).format(DATE_FORMATTER));
        event1.setIsAllDay("0");
        event1.setEventType(2);
        event1.setEventTypeName("会议");
        event1.setLocation("会议室A");
        event1.setColor("#1890ff");
        event1.setRemindMinutes(15);
        event1.setIsRepeat("0");
        event1.setDescription("讨论产品新功能设计方案");
        event1.setCreateBy(userId != null ? userId : 1L);
        event1.setCreateByName("管理员");
        events.add(event1);

        CalendarEventDTO event2 = new CalendarEventDTO();
        event2.setId("EVT-002");
        event2.setTitle("团队周会");
        event2.setStartTime(today.atTime(14, 0).format(DATE_FORMATTER));
        event2.setEndTime(today.atTime(15, 0).format(DATE_FORMATTER));
        event2.setIsAllDay("0");
        event2.setEventType(1);
        event2.setEventTypeName("日程");
        event2.setLocation("会议室B");
        event2.setColor("#52c41a");
        event2.setRemindMinutes(10);
        event2.setIsRepeat("1");
        event2.setRepeatRule("RRULE:FREQ=WEEKLY;BYDAY=MO");
        event2.setDescription("每周团队周会");
        event2.setCreateBy(userId != null ? userId : 1L);
        event2.setCreateByName("管理员");
        events.add(event2);

        CalendarEventDTO event3 = new CalendarEventDTO();
        event3.setId("EVT-003");
        event3.setTitle("项目截止日期");
        event3.setStartTime(today.plusDays(3).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        event3.setEndTime(today.plusDays(3).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        event3.setIsAllDay("1");
        event3.setEventType(3);
        event3.setEventTypeName("任务截止");
        event3.setColor("#fa8c16");
        event3.setRemindMinutes(60);
        event3.setIsRepeat("0");
        event3.setDescription("系统优化项目第二阶段截止");
        event3.setCreateBy(userId != null ? userId : 1L);
        event3.setCreateByName("管理员");
        event3.setProjectId("PROJECT-001");
        events.add(event3);

        CalendarEventDTO event4 = new CalendarEventDTO();
        event4.setId("EVT-004");
        event4.setTitle("生日会");
        event4.setStartTime(today.plusDays(5).atTime(15, 0).format(DATE_FORMATTER));
        event4.setEndTime(today.plusDays(5).atTime(17, 0).format(DATE_FORMATTER));
        event4.setIsAllDay("0");
        event4.setEventType(4);
        event4.setEventTypeName("生日");
        event4.setLocation("茶水间");
        event4.setColor("#eb2f96");
        event4.setRemindMinutes(30);
        event4.setIsRepeat("0");
        event4.setDescription("为本月生日员工庆祝");
        event4.setCreateBy(2L);
        event4.setCreateByName("张三");
        events.add(event4);

        return events;
    }

    /**
     * 创建日程事件
     */
    public CalendarEventDTO createCalendarEvent(SaveCalendarEventRequest request) {
        Long userId = LoginHelper.getUserId();
        log.info("创建日程事件: userId={}, title={}", userId, request.getTitle());

        CalendarEventDTO event = new CalendarEventDTO();
        event.setId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        event.setTitle(request.getTitle());
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());
        event.setIsAllDay(request.getIsAllDay() != null ? request.getIsAllDay() : "0");
        event.setEventType(request.getEventType() != null ? request.getEventType() : 1);
        event.setEventTypeName(request.getEventType() != null ? getEventTypeName(request.getEventType()) : "日程");
        event.setLocation(request.getLocation());
        event.setColor(request.getColor() != null ? request.getColor() : "#1890ff");
        event.setRemindMinutes(request.getRemindMinutes());
        event.setIsRepeat(request.getIsRepeat() != null ? request.getIsRepeat() : "0");
        event.setRepeatRule(request.getRepeatRule());
        event.setDescription(request.getDescription());
        event.setCreateBy(userId != null ? userId : 1L);
        event.setCreateByName(LoginHelper.getUsername() != null ? LoginHelper.getUsername() : "admin");
        event.setProjectId(request.getProjectId());

        return event;
    }

    /**
     * 删除日程事件
     */
    public boolean deleteCalendarEvent(String eventId) {
        Long userId = LoginHelper.getUserId();
        log.info("删除日程事件: userId={}, eventId={}", userId, eventId);
        // TODO: 实际业务逻辑，删除日程事件
        return true;
    }

    // ==================== 会议模块 ====================

    /**
     * 获取会议列表
     */
    public List<MeetingDTO> getMeetingList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取会议列表: userId={}", userId);

        List<MeetingDTO> meetings = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        MeetingDTO meeting1 = new MeetingDTO();
        meeting1.setId(1L);
        meeting1.setTitle("产品评审会议");
        meeting1.setContent("讨论产品新功能设计方案");
        meeting1.setMeetingType(1);
        meeting1.setMeetingTypeName("普通会议");
        meeting1.setStartTime(now.plusHours(2).format(DATE_FORMATTER));
        meeting1.setEndTime(now.plusHours(3).format(DATE_FORMATTER));
        meeting1.setDuration(60);
        meeting1.setLocation("会议室A");
        meeting1.setHostId(2L);
        meeting1.setHostName("张三");
        meeting1.setOrganizerId(userId != null ? userId : 1L);
        meeting1.setOrganizerName("管理员");
        meeting1.setParticipantIds(List.of(2L, 3L, 4L));
        meeting1.setParticipantNames("张三,李四,王五");
        meeting1.setParticipantCount(3);
        meeting1.setIsRemind("1");
        meeting1.setRemindMinutes(15);
        meeting1.setStatus(0);
        meeting1.setStatusName("待开始");
        meeting1.setCreateTime(now.minusDays(1).format(DATE_FORMATTER));
        meetings.add(meeting1);

        MeetingDTO meeting2 = new MeetingDTO();
        meeting2.setId(2L);
        meeting2.setTitle("周例会");
        meeting2.setContent("项目进度汇报和下周计划");
        meeting2.setMeetingType(1);
        meeting2.setMeetingTypeName("普通会议");
        meeting2.setStartTime(now.plusDays(1).withHour(10).withMinute(0).format(DATE_FORMATTER));
        meeting2.setEndTime(now.plusDays(1).withHour(11).withMinute(0).format(DATE_FORMATTER));
        meeting2.setDuration(60);
        meeting2.setLocation("会议室B");
        meeting2.setHostId(3L);
        meeting2.setHostName("李四");
        meeting2.setOrganizerId(userId != null ? userId : 1L);
        meeting2.setOrganizerName("管理员");
        meeting2.setParticipantIds(List.of(2L, 3L, 4L, 5L));
        meeting2.setParticipantNames("张三,李四,王五,赵六");
        meeting2.setParticipantCount(4);
        meeting2.setIsRemind("1");
        meeting2.setRemindMinutes(30);
        meeting2.setStatus(0);
        meeting2.setStatusName("待开始");
        meeting2.setCreateTime(now.minusDays(2).format(DATE_FORMATTER));
        meetings.add(meeting2);

        MeetingDTO meeting3 = new MeetingDTO();
        meeting3.setId(3L);
        meeting3.setTitle("技术分享会");
        meeting3.setContent("微服务架构最佳实践");
        meeting3.setMeetingType(2);
        meeting3.setMeetingTypeName("视频会议");
        meeting3.setMeetingUrl("https://meeting.example.com/abc123");
        meeting3.setStartTime(now.minusHours(1).format(DATE_FORMATTER));
        meeting3.setEndTime(now.format(DATE_FORMATTER));
        meeting3.setDuration(60);
        meeting3.setHostId(4L);
        meeting3.setHostName("王五");
        meeting3.setOrganizerId(4L);
        meeting3.setOrganizerName("王五");
        meeting3.setParticipantIds(List.of(1L, 2L, 3L));
        meeting3.setParticipantNames("管理员,张三,李四");
        meeting3.setParticipantCount(3);
        meeting3.setIsRemind("0");
        meeting3.setStatus(2);
        meeting3.setStatusName("已结束");
        meeting3.setMinutes("本次技术分享圆满结束，大家对微服务有了更深入的理解。");
        meeting3.setCreateTime(now.minusDays(3).format(DATE_FORMATTER));
        meetings.add(meeting3);

        return meetings;
    }

    /**
     * 创建会议
     */
    public MeetingDTO createMeeting(MeetingCreateRequest request) {
        Long userId = LoginHelper.getUserId();
        log.info("创建会议: userId={}, title={}", userId, request.getTitle());

        MeetingDTO meeting = new MeetingDTO();
        meeting.setId(System.currentTimeMillis());
        meeting.setTitle(request.getTitle());
        meeting.setContent(request.getContent());
        meeting.setMeetingType(request.getMeetingType() != null ? request.getMeetingType() : 1);
        meeting.setMeetingTypeName(request.getMeetingType() != null ? getMeetingTypeName(request.getMeetingType()) : "普通会议");
        meeting.setStartTime(request.getStartTime());
        meeting.setEndTime(request.getEndTime());
        meeting.setLocation(request.getLocation());
        meeting.setMeetingUrl(request.getMeetingUrl());
        meeting.setHostId(userId != null ? userId : 1L);
        meeting.setHostName(LoginHelper.getUsername() != null ? LoginHelper.getUsername() : "admin");
        meeting.setOrganizerId(userId != null ? userId : 1L);
        meeting.setOrganizerName(LoginHelper.getUsername() != null ? LoginHelper.getUsername() : "admin");
        meeting.setParticipantIds(request.getParticipantIds());
        meeting.setParticipantCount(request.getParticipantIds() != null ? request.getParticipantIds().size() : 0);
        meeting.setIsRemind(request.getIsRemind() != null ? request.getIsRemind() : "1");
        meeting.setRemindMinutes(request.getRemindMinutes() != null ? request.getRemindMinutes() : 15);
        meeting.setStatus(0);
        meeting.setStatusName("待开始");
        meeting.setCreateTime(LocalDateTime.now().format(DATE_FORMATTER));

        return meeting;
    }

    // ==================== 通讯录模块 ====================

    /**
     * 获取通讯录列表
     */
    public List<ContactDTO> getContactList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取通讯录列表: userId={}", userId);

        List<ContactDTO> contacts = new ArrayList<>();

        contacts.add(createContact(1L, "admin", "管理员", "13800138001", "技术部", "高级工程师"));
        contacts.add(createContact(2L, "zhangsan", "张三", "13800138002", "技术部", "架构师"));
        contacts.add(createContact(3L, "lisi", "李四", "13800138003", "产品部", "产品经理"));
        contacts.add(createContact(4L, "wangwu", "王五", "13800138004", "设计部", "UI设计师"));
        contacts.add(createContact(5L, "zhaoliu", "赵六", "13800138005", "市场部", "市场专员"));
        contacts.add(createContact(6L, "sunqi", "孙七", "13800138006", "人事部", "人事专员"));
        contacts.add(createContact(7L, "zhouba", "周八", "13800138007", "财务部", "财务会计"));
        contacts.add(createContact(8L, "wujiu", "吴九", "13800138008", "技术部", "开发工程师"));

        return contacts;
    }

    /**
     * 搜索通讯录
     */
    public List<ContactDTO> searchContact(ContactSearchDTO searchDTO) {
        Long userId = LoginHelper.getUserId();
        log.info("搜索通讯录: userId={}, keyword={}", userId, searchDTO.getKeyword());

        List<ContactDTO> allContacts = getContactList();
        if (searchDTO.getKeyword() == null || searchDTO.getKeyword().isBlank()) {
            return allContacts;
        }

        String keyword = searchDTO.getKeyword().toLowerCase();
        return allContacts.stream()
                .filter(c -> c.getRealName().toLowerCase().contains(keyword)
                        || c.getPhone().contains(keyword)
                        || (c.getUsername() != null && c.getUsername().toLowerCase().contains(keyword)))
                .toList();
    }

    // ==================== 考勤打卡模块 ====================

    /**
     * 打卡
     */
    public CheckinDTO checkin(CheckinRequest request) {
        Long userId = LoginHelper.getUserId();
        log.info("打卡: userId={}, type={}", userId, request.getCheckinType());

        CheckinDTO checkin = new CheckinDTO();
        checkin.setId(System.currentTimeMillis());
        checkin.setUserId(userId != null ? userId : 1L);
        checkin.setUserName(LoginHelper.getUsername() != null ? LoginHelper.getUsername() : "admin");
        checkin.setCheckinDate(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        checkin.setCheckinTime(LocalDateTime.now().format(DATE_FORMATTER));
        checkin.setCheckinType(request.getCheckinType());
        checkin.setStartLocation(request.getLocation());
        checkin.setStartLongitude(request.getLongitude());
        checkin.setStartLatitude(request.getLatitude());
        checkin.setRemark(request.getRemark());

        if (request.getCheckinType() == 1) {
            checkin.setStartTime(LocalDateTime.now().format(DATE_FORMATTER));
            checkin.setStartStatus(0); // 正常
        } else {
            checkin.setEndTime(LocalDateTime.now().format(DATE_FORMATTER));
            checkin.setEndStatus(0); // 正常
        }

        return checkin;
    }

    /**
     * 获取今日打卡记录
     */
    public CheckinDTO getTodayCheckin() {
        Long userId = LoginHelper.getUserId();
        log.info("获取今日打卡记录: userId={}", userId);

        CheckinDTO checkin = new CheckinDTO();
        checkin.setId(1L);
        checkin.setUserId(userId != null ? userId : 1L);
        checkin.setUserName("管理员");
        checkin.setCheckinDate(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        checkin.setStartTime("09:00:00");
        checkin.setEndTime("18:00:00");
        checkin.setStartStatus(0);
        checkin.setEndStatus(0);
        checkin.setStartLocation("公司总部");
        checkin.setEndLocation("公司总部");

        return checkin;
    }

    /**
     * 获取打卡统计
     */
    public CheckinStatsDTO getCheckinStats() {
        Long userId = LoginHelper.getUserId();
        log.info("获取打卡统计: userId={}", userId);

        CheckinStatsDTO stats = new CheckinStatsDTO();
        stats.setShouldCheckinDays(22);
        stats.setCheckedDays(20);
        stats.setNormalDays(18);
        stats.setLateCount(2);
        stats.setEarlyLeaveCount(0);
        stats.setAbsentCount(0);
        stats.setLeaveDays(2);
        stats.setOutingDays(0);
        stats.setNormalRate(90.0);

        List<CheckinStatsDTO.DailyCheckinDTO> dailyRecords = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            CheckinStatsDTO.DailyCheckinDTO daily = new CheckinStatsDTO.DailyCheckinDTO();
            daily.setDate(LocalDate.now().minusDays(i).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
            daily.setStartTime("09:00:00");
            daily.setEndTime(i == 0 ? null : "18:00:00");
            daily.setStartStatus(1);
            daily.setEndStatus(i == 0 ? 0 : 1);
            dailyRecords.add(daily);
        }
        stats.setDailyRecords(dailyRecords);

        return stats;
    }

    // ==================== 任务模块 ====================

    /**
     * 获取任务列表
     */
    public List<TaskDTO> getTaskList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取任务列表: userId={}", userId);

        List<TaskDTO> tasks = new ArrayList<>();

        TaskDTO task1 = new TaskDTO();
        task1.setId("TASK-001");
        task1.setTitle("修复登录页面BUG");
        task1.setDescription("用户反馈登录页面在某些浏览器下无法正常显示");
        task1.setProjectId("PROJECT-001");
        task1.setProjectName("系统优化项目");
        task1.setStatus("todo");
        task1.setStatusName("待办");
        task1.setPriority(4);
        task1.setPriorityName("紧急");
        task1.setAssigneeId(userId != null ? userId : 1L);
        task1.setAssigneeName("管理员");
        task1.setCreateBy(3L);
        task1.setCreateByName("李四");
        task1.setDueDate(LocalDate.now().plusDays(2).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        task1.setProgress(0);
        task1.setSubtaskCount(3);
        task1.setCompletedSubtaskCount(0);
        task1.setIsOverdue("0");
        task1.setCreateTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        tasks.add(task1);

        TaskDTO task2 = new TaskDTO();
        task2.setId("TASK-002");
        task2.setTitle("完成用户模块接口开发");
        task2.setDescription("开发用户管理的增删改查接口");
        task2.setProjectId("PROJECT-002");
        task2.setProjectName("后台管理系统");
        task2.setStatus("in_progress");
        task2.setStatusName("进行中");
        task2.setPriority(3);
        task2.setPriorityName("高");
        task2.setAssigneeId(userId != null ? userId : 1L);
        task2.setAssigneeName("管理员");
        task2.setCreateBy(2L);
        task2.setCreateByName("张三");
        task2.setStartDate(LocalDate.now().minusDays(5).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        task2.setDueDate(LocalDate.now().plusDays(5).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        task2.setEstimatedHours(16.0);
        task2.setActualHours(8.0);
        task2.setProgress(50);
        task2.setSubtaskCount(5);
        task2.setCompletedSubtaskCount(2);
        task2.setIsOverdue("0");
        task2.setCreateTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        tasks.add(task2);

        TaskDTO task3 = new TaskDTO();
        task3.setId("TASK-003");
        task3.setTitle("编写接口文档");
        task3.setDescription("整理并编写所有接口的API文档");
        task3.setProjectId("PROJECT-002");
        task3.setProjectName("后台管理系统");
        task3.setStatus("done");
        task3.setStatusName("已完成");
        task3.setPriority(2);
        task3.setPriorityName("中");
        task3.setAssigneeId(userId != null ? userId : 1L);
        task3.setAssigneeName("管理员");
        task3.setCreateBy(2L);
        task3.setCreateByName("张三");
        task3.setStartDate(LocalDate.now().minusDays(10).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        task3.setDueDate(LocalDate.now().minusDays(3).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        task3.setEstimatedHours(8.0);
        task3.setActualHours(10.0);
        task3.setProgress(100);
        task3.setIsOverdue("1");
        task3.setCreateTime(LocalDateTime.now().minusDays(10).format(DATE_FORMATTER));
        task3.setUpdateTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        tasks.add(task3);

        return tasks;
    }

    /**
     * 获取任务详情
     */
    public TaskDetailDTO getTaskDetail(String taskId) {
        Long userId = LoginHelper.getUserId();
        log.info("获取任务详情: userId={}, taskId={}", userId, taskId);

        TaskDetailDTO detail = new TaskDetailDTO();
        detail.setId(taskId);
        detail.setTitle("修复登录页面BUG");
        detail.setDescription("用户反馈登录页面在某些浏览器下无法正常显示，需要排查并修复问题。");
        detail.setProjectId("PROJECT-001");
        detail.setProjectName("系统优化项目");
        detail.setStageId("STAGE-001");
        detail.setStageName("开发阶段");
        detail.setStatus("todo");
        detail.setStatusName("待办");
        detail.setPriority(4);
        detail.setPriorityName("紧急");
        detail.setAssigneeId(userId != null ? userId : 1L);
        detail.setAssigneeName("管理员");
        detail.setCreateBy(3L);
        detail.setCreateByName("李四");
        detail.setStartDate(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        detail.setDueDate(LocalDate.now().plusDays(2).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        detail.setEstimatedHours(8.0);
        detail.setActualHours(0.0);
        detail.setProgress(0);
        detail.setTags(List.of("BUG", "前端"));
        detail.setIsOverdue("0");
        detail.setCreateTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        detail.setUpdateTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));

        return detail;
    }

    /**
     * 创建任务
     */
    public String createTask(TaskCreateRequest request) {
        Long userId = LoginHelper.getUserId();
        log.info("创建任务: userId={}, title={}", userId, request.getTitle());

        String taskId = "TASK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("任务创建成功: taskId={}", taskId);
        return taskId;
    }

    // ==================== 文件管理模块 ====================

    /**
     * 获取文件列表
     */
    public PageResult<FileDTO> listFiles(FileListQuery query) {
        Long userId = LoginHelper.getUserId();
        log.info("获取文件列表: userId={}, type={}, pageNum={}, pageSize={}",
                userId, query.getType(), query.getPageNum(), query.getPageSize());

        List<FileDTO> files = new ArrayList<>();

        if ("shareToMe".equals(query.getType())) {
            files.addAll(createShareToMeFiles(userId));
        } else if ("myShare".equals(query.getType())) {
            files.addAll(createMyShareFiles(userId));
        } else {
            files.addAll(createShareToMeFiles(userId));
        }

        int total = files.size();
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 10;
        int pageNum = query.getPageNum() != null ? query.getPageNum() : 1;
        int start = (pageNum - 1) * pageSize;
        int end = Math.min(start + pageSize, total);

        List<FileDTO> pagedFiles = start < total ? files.subList(start, end) : List.of();
        return PageResult.of(new ArrayList<>(pagedFiles), (long) total, pageNum, pageSize);
    }

    /**
     * 上传文件
     */
    public FileUploadResponse uploadFile(MultipartFile file, String type) {
        Long userId = LoginHelper.getUserId();
        log.info("上传文件: userId={}, fileName={}, size={}, type={}",
                userId, file.getOriginalFilename(), file.getSize(), type);

        String fileId = "FILE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String fileName = file.getOriginalFilename();

        FileUploadResponse response = new FileUploadResponse();
        response.setId(fileId);
        response.setFileName(fileName);
        response.setFileUrl("/fe/file/download/" + fileId);

        log.info("文件上传成功: fileId={}", fileId);
        return response;
    }

    /**
     * 下载文件
     */
    public void downloadFile(String fileId, HttpServletResponse response) {
        Long userId = LoginHelper.getUserId();
        log.info("下载文件: userId={}, fileId={}", userId, fileId);

        try {
            String fileName = "sample-file.pdf";
            byte[] content = "This is a sample file content for download.".getBytes();

            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment; filename=" + fileName);
            response.setContentLength(content.length);
            response.getOutputStream().write(content);
            response.getOutputStream().flush();
        } catch (Exception e) {
            log.error("文件下载失败: fileId={}", fileId, e);
        }
    }

    private List<FileDTO> createShareToMeFiles(Long userId) {
        List<FileDTO> files = new ArrayList<>();

        FileDTO file1 = new FileDTO();
        file1.setId("FILE-001");
        file1.setFileName("项目文档.pdf");
        file1.setFileSize(1024000L);
        file1.setFileSizeText(formatFileSize(1024000L));
        file1.setFileType("pdf");
        file1.setIcon("file-pdf");
        file1.setShareUser("张三");
        file1.setShareTime(LocalDateTime.now().minusHours(2).format(DATE_FORMATTER));
        file1.setDownloadCount(5);
        files.add(file1);

        FileDTO file2 = new FileDTO();
        file2.setId("FILE-002");
        file2.setFileName("会议记录.docx");
        file2.setFileSize(512000L);
        file2.setFileSizeText(formatFileSize(512000L));
        file2.setFileType("docx");
        file2.setIcon("file-word");
        file2.setShareUser("李四");
        file2.setShareTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        file2.setDownloadCount(3);
        files.add(file2);

        FileDTO file3 = new FileDTO();
        file3.setId("FILE-003");
        file3.setFileName("数据报表.xlsx");
        file3.setFileSize(2048000L);
        file3.setFileSizeText(formatFileSize(2048000L));
        file3.setFileType("xlsx");
        file3.setIcon("file-excel");
        file3.setShareUser("王五");
        file3.setShareTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        file3.setDownloadCount(8);
        files.add(file3);

        FileDTO file4 = new FileDTO();
        file4.setId("FILE-004");
        file4.setFileName("产品图片.png");
        file4.setFileSize(307200L);
        file4.setFileSizeText(formatFileSize(307200L));
        file4.setFileType("png");
        file4.setIcon("file-image");
        file4.setShareUser("赵六");
        file4.setShareTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        file4.setDownloadCount(12);
        files.add(file4);

        return files;
    }

    private List<FileDTO> createMyShareFiles(Long userId) {
        List<FileDTO> files = new ArrayList<>();

        FileDTO file1 = new FileDTO();
        file1.setId("FILE-MY-001");
        file1.setFileName("技术方案.pptx");
        file1.setFileSize(4096000L);
        file1.setFileSizeText(formatFileSize(4096000L));
        file1.setFileType("pptx");
        file1.setIcon("file-ppt");
        file1.setShareUser("我");
        file1.setShareTime(LocalDateTime.now().minusHours(5).format(DATE_FORMATTER));
        file1.setDownloadCount(10);
        files.add(file1);

        FileDTO file2 = new FileDTO();
        file2.setId("FILE-MY-002");
        file2.setFileName("需求文档.pdf");
        file2.setFileSize(1536000L);
        file2.setFileSizeText(formatFileSize(1536000L));
        file2.setFileType("pdf");
        file2.setIcon("file-pdf");
        file2.setShareUser("我");
        file2.setShareTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        file2.setDownloadCount(7);
        files.add(file2);

        return files;
    }

    private String formatFileSize(Long size) {
        if (size == null || size <= 0) {
            return "0 B";
        }
        if (size < 1024) {
            return size + " B";
        }
        int exp = (int) (Math.log(size.doubleValue()) / Math.log(1024));
        String unit = "KMGTPE".charAt(exp - 1) + "";
        return String.format("%.1f %sB", size / Math.pow(1024, exp), unit);
    }

    // ==================== 数据中心模块 ====================

    /**
     * 获取数据中心汇总数据
     *
     * @param timeRange 时间范围: week/month/quarter/year
     * @return 汇总统计数据
     */
    public DataCenterSummaryDTO getDataCenterSummary(String timeRange) {
        Long userId = LoginHelper.getUserId();
        log.info("获取数据中心汇总数据: userId={}, timeRange={}", userId, timeRange);

        DataCenterSummaryDTO summary = new DataCenterSummaryDTO();

        int multiplier = switch (timeRange) {
            case "week" -> 1;
            case "month" -> 4;
            case "quarter" -> 12;
            case "year" -> 48;
            default -> 4;
        };

        int totalTasks = 30 * multiplier;
        int completedTasks = 24 * multiplier;
        int ongoingTasks = 5 * multiplier;
        int overdueTasks = 1 * multiplier;

        int totalFlows = 20 * multiplier;
        int completedFlows = 17 * multiplier;
        int pendingFlows = 3 * multiplier;

        double efficiency = totalFlows > 0 ? (completedFlows * 100.0 / totalFlows) : 0.0;

        summary.setTotalTasks(totalTasks);
        summary.setCompletedTasks(completedTasks);
        summary.setOngoingTasks(ongoingTasks);
        summary.setOverdueTasks(overdueTasks);
        summary.setTotalFlows(totalFlows);
        summary.setCompletedFlows(completedFlows);
        summary.setPendingFlows(pendingFlows);
        summary.setEfficiency(Math.round(efficiency * 10) / 10.0);

        return summary;
    }

    /**
     * 获取数据中心趋势数据
     *
     * @param timeRange 时间范围: week/month/quarter
     * @return 趋势图数据
     */
    public TrendChartDTO getDataCenterTrend(String timeRange) {
        Long userId = LoginHelper.getUserId();
        log.info("获取数据中心趋势数据: userId={}, timeRange={}", userId, timeRange);

        TrendChartDTO trend = new TrendChartDTO();

        List<String> xAxis = switch (timeRange) {
            case "week" -> List.of("周一", "周二", "周三", "周四", "周五", "周六", "周日");
            case "month" -> List.of("第1周", "第2周", "第3周", "第4周");
            case "quarter" -> List.of("1月", "2月", "3月");
            default -> List.of("周一", "周二", "周三", "周四", "周五", "周六", "周日");
        };

        List<Integer> completedTaskData = switch (timeRange) {
            case "week" -> List.of(15, 20, 18, 25, 22, 10, 5);
            case "month" -> List.of(85, 92, 78, 95);
            case "quarter" -> List.of(280, 310, 295);
            default -> List.of(15, 20, 18, 25, 22, 10, 5);
        };

        List<Integer> startedFlowData = switch (timeRange) {
            case "week" -> List.of(10, 15, 12, 18, 16, 8, 3);
            case "month" -> List.of(55, 62, 48, 70);
            case "quarter" -> List.of(180, 205, 195);
            default -> List.of(10, 15, 12, 18, 16, 8, 3);
        };

        TrendChartDTO.SeriesDTO completedSeries = new TrendChartDTO.SeriesDTO();
        completedSeries.setName("完成任务");
        completedSeries.setData(completedTaskData);

        TrendChartDTO.SeriesDTO startedSeries = new TrendChartDTO.SeriesDTO();
        startedSeries.setName("发起流程");
        startedSeries.setData(startedFlowData);

        trend.setXAxis(xAxis);
        trend.setSeries(List.of(completedSeries, startedSeries));

        return trend;
    }

    /**
     * 获取数据中心分类占比
     *
     * @return 分类占比数据列表
     */
    public List<CategoryDTO> getDataCenterCategory() {
        Long userId = LoginHelper.getUserId();
        log.info("获取数据中心分类占比: userId={}", userId);

        List<CategoryDTO> categories = new ArrayList<>();

        CategoryDTO leaveCategory = new CategoryDTO();
        leaveCategory.setName("请假流程");
        leaveCategory.setValue(35);
        categories.add(leaveCategory);

        CategoryDTO purchaseCategory = new CategoryDTO();
        purchaseCategory.setName("采购流程");
        purchaseCategory.setValue(25);
        categories.add(purchaseCategory);

        CategoryDTO expenseCategory = new CategoryDTO();
        expenseCategory.setName("报销流程");
        expenseCategory.setValue(20);
        categories.add(expenseCategory);

        CategoryDTO otherCategory = new CategoryDTO();
        otherCategory.setName("其他");
        otherCategory.setValue(20);
        categories.add(otherCategory);

        return categories;
    }

    // ==================== 轮播图模块 ====================

    /**
     * 获取轮播图列表
     *
     * @param position 展示位置: home-首页, workgroup-工作组, special-专题页
     */
    public List<CarouselDTO> getCarouselList(String position) {
        Long userId = LoginHelper.getUserId();
        log.info("获取轮播图列表: userId={}, position={}", userId, position);

        List<CarouselDTO> carousels = new ArrayList<>();

        CarouselDTO carousel1 = new CarouselDTO();
        carousel1.setId("1");
        carousel1.setTitle("欢迎使用FlowEngine");
        carousel1.setImageUrl("/api/carousel/1.jpg");
        carousel1.setLinkUrl("/home");
        carousel1.setSort(1);
        carousel1.setStatus("active");
        carousel1.setPosition("home");
        carousels.add(carousel1);

        CarouselDTO carousel2 = new CarouselDTO();
        carousel2.setId("2");
        carousel2.setTitle("新功能上线");
        carousel2.setImageUrl("/api/carousel/2.jpg");
        carousel2.setLinkUrl("/news/123");
        carousel2.setSort(2);
        carousel2.setStatus("active");
        carousel2.setPosition("home");
        carousels.add(carousel2);

        CarouselDTO carousel3 = new CarouselDTO();
        carousel3.setId("3");
        carousel3.setTitle("工作流程优化");
        carousel3.setImageUrl("/api/carousel/3.jpg");
        carousel3.setLinkUrl("/workflow");
        carousel3.setSort(3);
        carousel3.setStatus("active");
        carousel3.setPosition("home");
        carousels.add(carousel3);

        CarouselDTO carousel4 = new CarouselDTO();
        carousel4.setId("4");
        carousel4.setTitle("工作组公告");
        carousel4.setImageUrl("/api/carousel/4.jpg");
        carousel4.setLinkUrl("/workgroup");
        carousel4.setSort(1);
        carousel4.setStatus("active");
        carousel4.setPosition("workgroup");
        carousels.add(carousel4);

        CarouselDTO carousel5 = new CarouselDTO();
        carousel5.setId("5");
        carousel5.setTitle("专题活动");
        carousel5.setImageUrl("/api/carousel/5.jpg");
        carousel5.setLinkUrl("/special/123");
        carousel5.setSort(1);
        carousel5.setStatus("active");
        carousel5.setPosition("special");
        carousels.add(carousel5);

        // 按位置过滤
        if (position != null && !position.isBlank()) {
            return carousels.stream()
                    .filter(c -> position.equals(c.getPosition()))
                    .toList();
        }

        // 默认返回首页轮播图
        return carousels.stream()
                .filter(c -> "home".equals(c.getPosition()))
                .toList();
    }

    // ==================== 用餐管理模块 ====================

    /**
     * 获取用餐配置
     */
    public MealConfigDTO getMealConfig() {
        Long userId = LoginHelper.getUserId();
        log.info("获取用餐配置: userId={}", userId);

        MealConfigDTO config = new MealConfigDTO();
        config.setLunchDeadline("10:30");
        config.setDinnerDeadline("16:30");
        config.setCurrentDate(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));

        return config;
    }

    /**
     * 获取今日订餐状态
     */
    public MealTodayDTO getTodayMeal() {
        Long userId = LoginHelper.getUserId();
        log.info("获取今日订餐状态: userId={}", userId);

        MealTodayDTO today = new MealTodayDTO();

        MealOrderDTO lunchOrder = new MealOrderDTO();
        lunchOrder.setStatus("ordered");
        lunchOrder.setOrdered(true);
        today.setLunchOrder(lunchOrder);

        MealOrderDTO dinnerOrder = new MealOrderDTO();
        dinnerOrder.setStatus("not_ordered");
        dinnerOrder.setOrdered(false);
        today.setDinnerOrder(dinnerOrder);

        return today;
    }

    /**
     * 提交订餐
     */
    public MealOrderResultDTO submitMealOrder(MealOrderRequest request) {
        Long userId = LoginHelper.getUserId();
        log.info("提交订餐: userId={}, type={}, status={}", userId, request.getType(), request.getStatus());

        MealOrderResultDTO result = new MealOrderResultDTO();
        result.setSuccess(true);

        if ("ordered".equals(request.getStatus())) {
            result.setMessage("订餐成功");
        } else if ("not_ordered".equals(request.getStatus())) {
            result.setMessage("已取消订餐");
        } else {
            result.setMessage("操作成功");
        }

        return result;
    }

    /**
     * 获取用餐统计
     */
    public MealStatisticsDTO getMealStatistics() {
        Long userId = LoginHelper.getUserId();
        log.info("获取用餐统计: userId={}", userId);

        MealStatisticsDTO statistics = new MealStatisticsDTO();
        statistics.setLunchTotal(50);
        statistics.setDinnerTotal(30);
        statistics.setLunchOrdered(45);
        statistics.setDinnerOrdered(25);

        return statistics;
    }

    // ==================== 值班管理模块 ====================

    /**
     * 获取值班表
     *
     * @param month 月份，格式: yyyy-MM
     */
    public List<DutyDTO> getDutyList(String month) {
        Long userId = LoginHelper.getUserId();
        log.info("获取值班表: userId={}, month={}", userId, month);

        List<DutyDTO> duties = new ArrayList<>();

        LocalDate today = LocalDate.now();
        for (int i = 0; i < 7; i++) {
            LocalDate date = today.plusDays(i);
            DutyDTO duty = new DutyDTO();
            duty.setId(String.valueOf(i + 1));
            duty.setDate(date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));

            if (i % 2 == 0) {
                duty.setShiftType("day");
                duty.setShiftName("白班");
                duty.setUserName("张三");
            } else {
                duty.setShiftType("night");
                duty.setShiftName("夜班");
                duty.setUserName("李四");
            }
            duty.setUserId((long) (i % 2 + 2));
            duty.setUserAvatar("/api/avatar/" + (i % 2 + 2) + ".jpg");
            duties.add(duty);
        }

        return duties;
    }

    /**
     * 获取值班统计
     */
    public DutyStatsDTO getDutyStats() {
        Long userId = LoginHelper.getUserId();
        log.info("获取值班统计: userId={}", userId);

        DutyStatsDTO stats = new DutyStatsDTO();
        stats.setDayShiftCount(15);
        stats.setNightShiftCount(15);
        stats.setMyShiftCount(3);

        return stats;
    }

    // ==================== 流程任务模块 ====================

    /**
     * 获取待办任务列表
     *
     * @param query 查询参数
     * @return 分页后的待办任务列表
     */
    public PageResultDTO<TodoTaskDTO> getTodoTasks(TodoTaskQuery query) {
        Long userId = LoginHelper.getUserId();
        log.info("获取待办任务列表: userId={}, query={}", userId, query);

        List<TodoTaskDTO> allTasks = generateTodoTasks(userId);

        // 按紧急程度筛选
        List<TodoTaskDTO> filteredTasks = switch (query.getUrgency() != null ? query.getUrgency() : "all") {
            case "urgent" -> allTasks.stream().filter(t -> "urgent".equals(t.getUrgency())).toList();
            case "normal" -> allTasks.stream().filter(t -> "normal".equals(t.getUrgency())).toList();
            case "timeout" -> allTasks.stream().filter(t -> "timeout".equals(t.getUrgency())).toList();
            default -> allTasks;
        };

        // 分页
        int total = filteredTasks.size();
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 10;
        int pageNum = query.getPageNum() != null ? query.getPageNum() : 1;
        int fromIndex = (pageNum - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);

        List<TodoTaskDTO> pagedList = fromIndex < total
                ? filteredTasks.subList(fromIndex, toIndex)
                : List.of();

        return PageResultDTO.of(pagedList, (long) total, pageNum, pageSize);
    }

    /**
     * 生成模拟待办任务数据
     */
    private List<TodoTaskDTO> generateTodoTasks(Long userId) {
        List<TodoTaskDTO> tasks = new ArrayList<>();

        TodoTaskDTO task1 = new TodoTaskDTO();
        task1.setTaskId("TASK-001");
        task1.setTaskName("审批请假申请");
        task1.setProcessName("请假流程");
        task1.setInitiator("张三");
        task1.setCreateTime(LocalDateTime.now().minusHours(2).format(DATE_FORMATTER));
        task1.setCurrentStep("部门经理审批");
        task1.setUrgency("urgent");
        task1.setDueTime(LocalDateTime.now().plusDays(1).format(DATE_FORMATTER));
        task1.setInstanceId("INST-001");
        task1.setFormId("FORM-LEAVE-001");
        task1.setAbstractInfo("[{\"label\":\"请假类型\",\"content\":\"年假\"},{\"label\":\"请假天数\",\"content\":\"5天\"}]");
        task1.setConsumeTime("2小时");
        task1.setReadFlag("0");
        tasks.add(task1);

        TodoTaskDTO task2 = new TodoTaskDTO();
        task2.setTaskId("TASK-002");
        task2.setTaskName("审批采购申请");
        task2.setProcessName("采购流程");
        task2.setInitiator("李四");
        task2.setCreateTime(LocalDateTime.now().minusHours(5).format(DATE_FORMATTER));
        task2.setCurrentStep("财务审批");
        task2.setUrgency("normal");
        task2.setDueTime(LocalDateTime.now().plusDays(3).format(DATE_FORMATTER));
        task2.setInstanceId("INST-002");
        task2.setFormId("FORM-PURCHASE-001");
        task2.setAbstractInfo("[{\"label\":\"采购物品\",\"content\":\"办公电脑\"},{\"label\":\"预算金额\",\"content\":\"15000元\"}]");
        task2.setConsumeTime("5小时");
        task2.setReadFlag("0");
        tasks.add(task2);

        TodoTaskDTO task3 = new TodoTaskDTO();
        task3.setTaskId("TASK-003");
        task3.setTaskName("审批费用报销");
        task3.setProcessName("费用报销流程");
        task3.setInitiator("王五");
        task3.setCreateTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        task3.setCurrentStep("部门主管审批");
        task3.setUrgency("urgent");
        task3.setDueTime(LocalDateTime.now().format(DATE_FORMATTER));
        task3.setInstanceId("INST-003");
        task3.setFormId("FORM-EXPENSE-001");
        task3.setAbstractInfo("[{\"label\":\"报销金额\",\"content\":\"5000元\"},{\"label\":\"报销类型\",\"content\":\"差旅费\"}]");
        task3.setConsumeTime("1天");
        task3.setReadFlag("1");
        tasks.add(task3);

        TodoTaskDTO task4 = new TodoTaskDTO();
        task4.setTaskId("TASK-004");
        task4.setTaskName("审批加班申请");
        task4.setProcessName("加班流程");
        task4.setInitiator("赵六");
        task4.setCreateTime(LocalDateTime.now().minusHours(8).format(DATE_FORMATTER));
        task4.setCurrentStep("HR审批");
        task4.setUrgency("normal");
        task4.setDueTime(LocalDateTime.now().plusDays(2).format(DATE_FORMATTER));
        task4.setInstanceId("INST-004");
        task4.setFormId("FORM-OVERTIME-001");
        task4.setAbstractInfo("[{\"label\":\"加班日期\",\"content\":\"2026-04-30\"},{\"label\":\"加班时长\",\"content\":\"8小时\"}]");
        task4.setConsumeTime("8小时");
        task4.setReadFlag("0");
        tasks.add(task4);

        TodoTaskDTO task5 = new TodoTaskDTO();
        task5.setTaskId("TASK-005");
        task5.setTaskName("审批合同");
        task5.setProcessName("合同流程");
        task5.setInitiator("钱七");
        task5.setCreateTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        task5.setCurrentStep("法务审批");
        task5.setUrgency("timeout");
        task5.setDueTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        task5.setInstanceId("INST-005");
        task5.setFormId("FORM-CONTRACT-001");
        task5.setAbstractInfo("[{\"label\":\"合同类型\",\"content\":\"采购合同\"},{\"label\":\"合同金额\",\"content\":\"100000元\"}]");
        task5.setConsumeTime("2天");
        task5.setReadFlag("0");
        tasks.add(task5);

        return tasks;
    }

    /**
     * 获取已办任务列表
     *
     * @param query 查询参数
     * @return 分页后的已办任务列表
     */
    public PageResultDTO<DoneTaskDTO> getDoneTasks(DoneTaskQuery query) {
        Long userId = LoginHelper.getUserId();
        log.info("获取已办任务列表: userId={}, query={}", userId, query);

        List<DoneTaskDTO> allTasks = generateDoneTasks(userId);

        // 分页
        int total = allTasks.size();
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 10;
        int pageNum = query.getPageNum() != null ? query.getPageNum() : 1;
        int fromIndex = (pageNum - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);

        List<DoneTaskDTO> pagedList = fromIndex < total
                ? allTasks.subList(fromIndex, toIndex)
                : List.of();

        return PageResultDTO.of(pagedList, (long) total, pageNum, pageSize);
    }

    /**
     * 生成模拟已办任务数据
     */
    private List<DoneTaskDTO> generateDoneTasks(Long userId) {
        List<DoneTaskDTO> tasks = new ArrayList<>();

        DoneTaskDTO task1 = new DoneTaskDTO();
        task1.setTaskId("DONE-001");
        task1.setTaskName("审批请假申请");
        task1.setProcessName("请假流程");
        task1.setInitiator("张三");
        task1.setDoneTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        task1.setCurrentStep("已完成");
        task1.setOpinion("同意");
        task1.setResult("agree");
        task1.setInstanceId("INST-101");
        task1.setFormId("FORM-LEAVE-001");
        task1.setStartTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        task1.setTotalTime("1天");
        tasks.add(task1);

        DoneTaskDTO task2 = new DoneTaskDTO();
        task2.setTaskId("DONE-002");
        task2.setTaskName("审批采购申请");
        task2.setProcessName("采购流程");
        task2.setInitiator("李四");
        task2.setDoneTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        task2.setCurrentStep("已完成");
        task2.setOpinion("同意，请尽快采购");
        task2.setResult("agree");
        task2.setInstanceId("INST-102");
        task2.setFormId("FORM-PURCHASE-001");
        task2.setStartTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        task2.setTotalTime("1天");
        tasks.add(task2);

        DoneTaskDTO task3 = new DoneTaskDTO();
        task3.setTaskId("DONE-003");
        task3.setTaskName("审批费用报销");
        task3.setProcessName("费用报销流程");
        task3.setInitiator("王五");
        task3.setDoneTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        task3.setCurrentStep("已完成");
        task3.setOpinion("报销金额与实际不符，退回修改");
        task3.setResult("reject");
        task3.setInstanceId("INST-103");
        task3.setFormId("FORM-EXPENSE-001");
        task3.setStartTime(LocalDateTime.now().minusDays(4).format(DATE_FORMATTER));
        task3.setTotalTime("1天");
        tasks.add(task3);

        DoneTaskDTO task4 = new DoneTaskDTO();
        task4.setTaskId("DONE-004");
        task4.setTaskName("审批加班申请");
        task4.setProcessName("加班流程");
        task4.setInitiator("赵六");
        task4.setDoneTime(LocalDateTime.now().minusDays(4).format(DATE_FORMATTER));
        task4.setCurrentStep("已完成");
        task4.setOpinion("同意加班");
        task4.setResult("agree");
        task4.setInstanceId("INST-104");
        task4.setFormId("FORM-OVERTIME-001");
        task4.setStartTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        task4.setTotalTime("2天");
        tasks.add(task4);

        DoneTaskDTO task5 = new DoneTaskDTO();
        task5.setTaskId("DONE-005");
        task5.setTaskName("审批出差申请");
        task5.setProcessName("出差流程");
        task5.setInitiator("钱七");
        task5.setDoneTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        task5.setCurrentStep("已完成");
        task5.setOpinion("同意出差申请");
        task5.setResult("agree");
        task5.setInstanceId("INST-105");
        task5.setFormId("FORM-TRAVEL-001");
        task5.setStartTime(LocalDateTime.now().minusDays(6).format(DATE_FORMATTER));
        task5.setTotalTime("3天");
        tasks.add(task5);

        return tasks;
    }

    /**
     * 获取我发起的流程列表
     *
     * @param query 查询参数
     * @return 分页后的我发起的流程列表
     */
    public PageResultDTO<MyApplyDTO> getMyApplyList(MyApplyQuery query) {
        Long userId = LoginHelper.getUserId();
        log.info("获取我发起的流程列表: userId={}, query={}", userId, query);

        List<MyApplyDTO> allApplies = generateMyApplyList(userId);

        // 按状态筛选
        List<MyApplyDTO> filteredList = switch (query.getStatus() != null ? query.getStatus() : "all") {
            case "running" -> allApplies.stream().filter(a -> "running".equals(a.getStatus())).toList();
            case "completed" -> allApplies.stream().filter(a -> "completed".equals(a.getStatus())).toList();
            case "cancelled" -> allApplies.stream().filter(a -> "cancelled".equals(a.getStatus())).toList();
            default -> allApplies;
        };

        // 分页
        int total = filteredList.size();
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 10;
        int pageNum = query.getPageNum() != null ? query.getPageNum() : 1;
        int fromIndex = (pageNum - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);

        List<MyApplyDTO> pagedList = fromIndex < total
                ? filteredList.subList(fromIndex, toIndex)
                : List.of();

        return PageResultDTO.of(pagedList, (long) total, pageNum, pageSize);
    }

    /**
     * 生成模拟我发起的流程数据
     */
    private List<MyApplyDTO> generateMyApplyList(Long userId) {
        List<MyApplyDTO> applies = new ArrayList<>();

        MyApplyDTO apply1 = new MyApplyDTO();
        apply1.setInstanceId("INST-MY-001");
        apply1.setProcessName("请假流程");
        apply1.setStartTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        apply1.setCurrentStep("部门经理审批");
        apply1.setStatus("running");
        apply1.setCurrentAssignee("王经理");
        apply1.setFormId("FORM-LEAVE-001");
        apply1.setProcessDefinitionKey("leave");
        apply1.setAbstractInfo("[{\"label\":\"请假类型\",\"content\":\"年假\"},{\"label\":\"请假天数\",\"content\":\"5天\"}]");
        apply1.setConsumeTime("1天");
        applies.add(apply1);

        MyApplyDTO apply2 = new MyApplyDTO();
        apply2.setInstanceId("INST-MY-002");
        apply2.setProcessName("费用报销流程");
        apply2.setStartTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        apply2.setCurrentStep("财务审批");
        apply2.setStatus("running");
        apply2.setCurrentAssignee("张会计");
        apply2.setFormId("FORM-EXPENSE-001");
        apply2.setProcessDefinitionKey("expense");
        apply2.setAbstractInfo("[{\"label\":\"报销金额\",\"content\":\"3000元\"},{\"label\":\"报销类型\",\"content\":\"差旅费\"}]");
        apply2.setConsumeTime("3天");
        applies.add(apply2);

        MyApplyDTO apply3 = new MyApplyDTO();
        apply3.setInstanceId("INST-MY-003");
        apply3.setProcessName("加班流程");
        apply3.setStartTime(LocalDateTime.now().minusDays(5).format(DATE_FORMATTER));
        apply3.setCurrentStep("已完成");
        apply3.setStatus("completed");
        apply3.setCurrentAssignee("");
        apply3.setFormId("FORM-OVERTIME-001");
        apply3.setProcessDefinitionKey("overtime");
        apply3.setEndTime(LocalDateTime.now().minusDays(4).format(DATE_FORMATTER));
        apply3.setAbstractInfo("[{\"label\":\"加班日期\",\"content\":\"2026-04-25\"},{\"label\":\"加班时长\",\"content\":\"4小时\"}]");
        apply3.setConsumeTime("1天");
        applies.add(apply3);

        MyApplyDTO apply4 = new MyApplyDTO();
        apply4.setInstanceId("INST-MY-004");
        apply4.setProcessName("采购流程");
        apply4.setStartTime(LocalDateTime.now().minusDays(7).format(DATE_FORMATTER));
        apply4.setCurrentStep("已取消");
        apply4.setStatus("cancelled");
        apply4.setCurrentAssignee("");
        apply4.setFormId("FORM-PURCHASE-001");
        apply4.setProcessDefinitionKey("purchase");
        apply4.setEndTime(LocalDateTime.now().minusDays(6).format(DATE_FORMATTER));
        apply4.setAbstractInfo("[{\"label\":\"采购物品\",\"content\":\"办公桌\"},{\"label\":\"预算金额\",\"content\":\"2000元\"}]");
        apply4.setConsumeTime("1天");
        applies.add(apply4);

        MyApplyDTO apply5 = new MyApplyDTO();
        apply5.setInstanceId("INST-MY-005");
        apply5.setProcessName("出差流程");
        apply5.setStartTime(LocalDateTime.now().minusDays(10).format(DATE_FORMATTER));
        apply5.setCurrentStep("已完成");
        apply5.setStatus("completed");
        apply5.setCurrentAssignee("");
        apply5.setFormId("FORM-TRAVEL-001");
        apply5.setProcessDefinitionKey("travel");
        apply5.setEndTime(LocalDateTime.now().minusDays(8).format(DATE_FORMATTER));
        apply5.setAbstractInfo("[{\"label\":\"出差地点\",\"content\":\"北京\"},{\"label\":\"出差天数\",\"content\":\"3天\"}]");
        apply5.setConsumeTime("2天");
        applies.add(apply5);

        return applies;
    }

    /**
     * 获取抄送我的任务列表
     *
     * @param query 查询参数
     * @return 分页后的抄送我的任务列表
     */
    public PageResultDTO<CcTaskDTO> getCcTasks(CcTaskQuery query) {
        Long userId = LoginHelper.getUserId();
        log.info("获取抄送我的任务列表: userId={}, query={}", userId, query);

        List<CcTaskDTO> allTasks = generateCcTasks(userId);

        // 分页
        int total = allTasks.size();
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 10;
        int pageNum = query.getPageNum() != null ? query.getPageNum() : 1;
        int fromIndex = (pageNum - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);

        List<CcTaskDTO> pagedList = fromIndex < total
                ? allTasks.subList(fromIndex, toIndex)
                : List.of();

        return PageResultDTO.of(pagedList, (long) total, pageNum, pageSize);
    }

    /**
     * 生成模拟抄送我的任务数据
     */
    private List<CcTaskDTO> generateCcTasks(Long userId) {
        List<CcTaskDTO> tasks = new ArrayList<>();

        CcTaskDTO task1 = new CcTaskDTO();
        task1.setCcId("CC-001");
        task1.setTaskName("审批合同");
        task1.setProcessName("合同流程");
        task1.setInitiator("赵六");
        task1.setCcTime(LocalDateTime.now().minusHours(3).format(DATE_FORMATTER));
        task1.setCurrentStep("法务审批");
        task1.setReadStatus(false);
        task1.setInstanceId("INST-CC-001");
        task1.setFormId("FORM-CONTRACT-001");
        task1.setTaskId("TASK-CC-001");
        task1.setStartTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        task1.setCcBy("系统");
        task1.setRemark("抄送您知悉");
        tasks.add(task1);

        CcTaskDTO task2 = new CcTaskDTO();
        task2.setCcId("CC-002");
        task2.setTaskName("审批采购申请");
        task2.setProcessName("采购流程");
        task2.setInitiator("钱七");
        task2.setCcTime(LocalDateTime.now().minusHours(8).format(DATE_FORMATTER));
        task2.setCurrentStep("财务审批");
        task2.setReadStatus(false);
        task2.setInstanceId("INST-CC-002");
        task2.setFormId("FORM-PURCHASE-001");
        task2.setTaskId("TASK-CC-002");
        task2.setStartTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        task2.setCcBy("财务部");
        task2.setRemark("抄送您知悉");
        tasks.add(task2);

        CcTaskDTO task3 = new CcTaskDTO();
        task3.setCcId("CC-003");
        task3.setTaskName("审批请假申请");
        task3.setProcessName("请假流程");
        task3.setInitiator("孙八");
        task3.setCcTime(LocalDateTime.now().minusDays(1).format(DATE_FORMATTER));
        task3.setCurrentStep("HR审批");
        task3.setReadStatus(true);
        task3.setInstanceId("INST-CC-003");
        task3.setFormId("FORM-LEAVE-001");
        task3.setTaskId("TASK-CC-003");
        task3.setStartTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        task3.setCcBy("HR小李");
        task3.setRemark("相关人员需知悉");
        tasks.add(task3);

        CcTaskDTO task4 = new CcTaskDTO();
        task4.setCcId("CC-004");
        task4.setTaskName("审批费用报销");
        task4.setProcessName("费用报销流程");
        task4.setInitiator("周九");
        task4.setCcTime(LocalDateTime.now().minusDays(2).format(DATE_FORMATTER));
        task4.setCurrentStep("部门主管审批");
        task4.setReadStatus(true);
        task4.setInstanceId("INST-CC-004");
        task4.setFormId("FORM-EXPENSE-001");
        task4.setTaskId("TASK-CC-004");
        task4.setStartTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        task4.setCcBy("财务部");
        task4.setRemark("抄送您了解进度");
        tasks.add(task4);

        CcTaskDTO task5 = new CcTaskDTO();
        task5.setCcId("CC-005");
        task5.setTaskName("审批出差申请");
        task5.setProcessName("出差流程");
        task5.setInitiator("吴十");
        task5.setCcTime(LocalDateTime.now().minusDays(3).format(DATE_FORMATTER));
        task5.setCurrentStep("总经理审批");
        task5.setReadStatus(true);
        task5.setInstanceId("INST-CC-005");
        task5.setFormId("FORM-TRAVEL-001");
        task5.setTaskId("TASK-CC-005");
        task5.setStartTime(LocalDateTime.now().minusDays(4).format(DATE_FORMATTER));
        task5.setCcBy("行政部");
        task5.setRemark("抄送您了解情况");
        tasks.add(task5);

        return tasks;
    }

    // ==================== 私有辅助方法 ====================

    private ContactDTO createContact(Long userId, String username, String realName, String phone, String deptName, String post) {
        ContactDTO contact = new ContactDTO();
        contact.setUserId(userId);
        contact.setUsername(username);
        contact.setNickName(realName);
        contact.setRealName(realName);
        contact.setPhone(phone);
        contact.setEmail(username + "@example.com");
        contact.setAvatar("/static/avatar/" + userId + ".jpg");
        contact.setSex(1);
        contact.setDeptName(deptName);
        contact.setPost(post);
        contact.setEmpNo("EMP" + String.format("%04d", userId));
        contact.setOrderNum(userId.intValue());
        return contact;
    }

    private String getEventTypeName(Integer eventType) {
        return switch (eventType) {
            case 1 -> "日程";
            case 2 -> "会议";
            case 3 -> "任务截止";
            case 4 -> "生日";
            case 5 -> "节假日";
            default -> "其他";
        };
    }

    private String getMeetingTypeName(Integer meetingType) {
        return switch (meetingType) {
            case 1 -> "普通会议";
            case 2 -> "视频会议";
            case 3 -> "语音会议";
            default -> "其他";
        };
    }

    // ==================== 待办统计模块 ====================

    /**
     * 获取待办统计数据
     * 对应前端 BacklogPanel 组件
     */
    public BacklogStatsDTO getBacklogStats() {
        Long userId = LoginHelper.getUserId();
        log.info("获取待办统计数据: userId={}", userId);

        BacklogStatsDTO stats = new BacklogStatsDTO();
        stats.setDoNum(8);
        stats.setDealNum(25);
        stats.setCcMyNum(3);

        return stats;
    }

    // ==================== 工作小组模块 ====================

    /**
     * 获取工作小组列表
     */
    public List<WorkGroupDTO> getWorkGroupList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取工作小组列表: userId={}", userId);

        List<WorkGroupDTO> groups = new ArrayList<>();

        WorkGroupDTO group1 = new WorkGroupDTO();
        group1.setId("1");
        group1.setName("项目A开发组");
        group1.setDescription("负责项目A的开发工作");
        group1.setMemberCount(5);
        group1.setTaskCount(20);
        group1.setCompletedCount(15);
        group1.setCoverImage("/api/group/1.jpg");
        groups.add(group1);

        WorkGroupDTO group2 = new WorkGroupDTO();
        group2.setId("2");
        group2.setName("项目B开发组");
        group2.setDescription("负责项目B的开发工作");
        group2.setMemberCount(4);
        group2.setTaskCount(15);
        group2.setCompletedCount(10);
        group2.setCoverImage("/api/group/2.jpg");
        groups.add(group2);

        WorkGroupDTO group3 = new WorkGroupDTO();
        group3.setId("3");
        group3.setName("技术架构组");
        group3.setDescription("负责技术架构设计和评审");
        group3.setMemberCount(3);
        group3.setTaskCount(8);
        group3.setCompletedCount(6);
        group3.setCoverImage("/api/group/3.jpg");
        groups.add(group3);

        return groups;
    }

    /**
     * 获取小组成员进度
     * 对应前端 WorkGroupPanel 组件
     */
    public List<WorkGroupMemberDTO> getGroupMembers(String groupId) {
        Long userId = LoginHelper.getUserId();
        log.info("获取小组成员进度: userId={}, groupId={}", userId, groupId);

        List<WorkGroupMemberDTO> members = new ArrayList<>();

        WorkGroupMemberDTO member1 = new WorkGroupMemberDTO();
        member1.setUserId("1001");
        member1.setUserName("张三");
        member1.setAvatar("/api/avatar/1001.jpg");
        member1.setProjectCount(3);
        member1.setTaskCount(15);
        member1.setFinishCount(12);
        member1.setUnfinishCount(3);
        member1.setDeadlineCount(1);
        member1.setDeadlineRate(6.7);
        members.add(member1);

        WorkGroupMemberDTO member2 = new WorkGroupMemberDTO();
        member2.setUserId("1002");
        member2.setUserName("李四");
        member2.setAvatar("/api/avatar/1002.jpg");
        member2.setProjectCount(2);
        member2.setTaskCount(10);
        member2.setFinishCount(8);
        member2.setUnfinishCount(2);
        member2.setDeadlineCount(0);
        member2.setDeadlineRate(0.0);
        members.add(member2);

        WorkGroupMemberDTO member3 = new WorkGroupMemberDTO();
        member3.setUserId("1003");
        member3.setUserName("王五");
        member3.setAvatar("/api/avatar/1003.jpg");
        member3.setProjectCount(2);
        member3.setTaskCount(12);
        member3.setFinishCount(9);
        member3.setUnfinishCount(3);
        member3.setDeadlineCount(2);
        member3.setDeadlineRate(16.7);
        members.add(member3);

        return members;
    }

    // ==================== 专题模块 ====================

    /**
     * 获取专题列表
     * 对应前端 AffairsTopicPanel 组件
     */
    public List<TopicDTO> getTopicList() {
        Long userId = LoginHelper.getUserId();
        log.info("获取专题列表: userId={}", userId);

        List<TopicDTO> topics = new ArrayList<>();

        // 员工服务专题
        TopicDTO topic1 = new TopicDTO();
        topic1.setId("1");
        topic1.setTitle("员工服务");
        topic1.setIcon("people");
        topic1.setColor("#1890ff");
        topic1.setItemCount(10);

        List<TopicItemDTO> topic1Items = new ArrayList<>();
        topic1Items.add(createTopicItem("101", "请假申请", "calendar"));
        topic1Items.add(createTopicItem("102", "报销申请", "wallet"));
        topic1Items.add(createTopicItem("103", "加班申请", "clock"));
        topic1.setItems(topic1Items);
        topics.add(topic1);

        // 行政事务专题
        TopicDTO topic2 = new TopicDTO();
        topic2.setId("2");
        topic2.setTitle("行政事务");
        topic2.setIcon("briefcase");
        topic2.setColor("#52c41a");
        topic2.setItemCount(8);

        List<TopicItemDTO> topic2Items = new ArrayList<>();
        topic2Items.add(createTopicItem("201", "用章申请", "stamp"));
        topic2Items.add(createTopicItem("202", "物资领用", "box"));
        topic2.setItems(topic2Items);
        topics.add(topic2);

        // IT服务专题
        TopicDTO topic3 = new TopicDTO();
        topic3.setId("3");
        topic3.setTitle("IT服务");
        topic3.setIcon("computer");
        topic3.setColor("#722ed1");
        topic3.setItemCount(5);

        List<TopicItemDTO> topic3Items = new ArrayList<>();
        topic3Items.add(createTopicItem("301", "设备报修", "tool"));
        topic3Items.add(createTopicItem("302", "网络申请", "network"));
        topic3.setItems(topic3Items);
        topics.add(topic3);

        // 财务专题
        TopicDTO topic4 = new TopicDTO();
        topic4.setId("4");
        topic4.setTitle("财务");
        topic4.setIcon("money");
        topic4.setColor("#fa8c16");
        topic4.setItemCount(6);

        List<TopicItemDTO> topic4Items = new ArrayList<>();
        topic4Items.add(createTopicItem("401", "付款申请", "payment"));
        topic4Items.add(createTopicItem("402", "预算申请", "budget"));
        topic4.setItems(topic4Items);
        topics.add(topic4);

        return topics;
    }

    // ==================== 导航模块 ====================

    /**
     * 获取平台导航列表
     * 对应前端 AffairsPlatformNavPanel 组件
     */
    public List<NavDTO> getNavList(String type) {
        Long userId = LoginHelper.getUserId();
        log.info("获取平台导航: userId={}, type={}", userId, type);

        List<NavDTO> navs = new ArrayList<>();

        if (type == null || "main".equals(type)) {
            // 主导航
            navs.add(createNav("1", "流程中心", "flow", "/flow", "发起和管理流程"));
            navs.add(createNav("2", "任务管理", "task", "/task", "查看和处理任务"));
            navs.add(createNav("3", "项目管理", "project", "/project", "管理项目进度"));
            navs.add(createNav("4", "数据分析", "chart", "/analysis", "查看数据报表"));
        } else if ("side".equals(type)) {
            // 侧边栏导航
            navs.add(createNav("s1", "首页", "home", "/home", "返回首页"));
            navs.add(createNav("s2", "通讯录", "contacts", "/contacts", "企业通讯录"));
            navs.add(createNav("s3", "日程", "calendar", "/schedule", "日程安排"));
        } else if ("quick".equals(type)) {
            // 快捷导航
            navs.add(createNav("q1", "新建流程", "plus", "/flow/new", "发起新流程"));
            navs.add(createNav("q2", "新建任务", "check", "/task/new", "创建新任务"));
            navs.add(createNav("q3", "会议预约", "video", "/meeting/new", "预约会议室"));
            navs.add(createNav("q4", "考勤打卡", "location", "/checkin", "上下班打卡"));
        }

        return navs;
    }

    // ==================== 私有辅助方法 ====================

    private TopicItemDTO createTopicItem(String id, String name, String icon) {
        TopicItemDTO item = new TopicItemDTO();
        item.setId(id);
        item.setName(name);
        item.setIcon(icon);
        return item;
    }

    private NavDTO createNav(String id, String name, String icon, String link, String description) {
        NavDTO nav = new NavDTO();
        nav.setId(id);
        nav.setName(name);
        nav.setIcon(icon);
        nav.setLink(link);
        nav.setDescription(description);
        return nav;
    }
}
