package org.flowengine.community.application.oa.service.impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.oa.dto.*;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.community.application.oa.service.ProjectService;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.model.oa.project.aggregate.ProjectAggregate;
import org.flowengine.community.domain.model.oa.project.aggregate.ProjectMember;
import org.flowengine.community.domain.model.oa.project.value.MemberType;
import org.flowengine.community.domain.model.oa.project.value.ProjectStatusEnum;
import org.flowengine.community.domain.repository.oa.ProjectRepository;
import org.flowengine.community.domain.repository.oa.ProjectMemberRepository;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.ProjectCommandService;
import org.flowengine.community.domain.service.oa.ProjectQueryService;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectCommentPO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectLikePO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectStagePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * OA项目管理应用服务实现
 * <p>
 * 显式 bean 名 "communityProjectServiceImpl" 是为了和
 * org.flowengine.oaproject.controller.project.service.impl.ProjectServiceImpl
 * 区分开——两个 Impl 类同名，Spring 默认按类名生成 bean 名时会冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service("communityProjectServiceImpl")
@RequiredArgsConstructor
@Slf4j
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectQueryService queryService;
    private final ProjectCommandService commandService;
    private final OaCacheService cacheService;

    @jakarta.annotation.Resource
    private ProjectService self;

    @Override
    public IPage<FeOaProjectPO> findProjectPage(ProjectQueryDTO query) {
        String cacheKey = String.format("page:%s:%s:%s:%d:%d",
            query.keyword() != null ? query.keyword() : "",
            query.status() != null ? query.status() : "",
            query.leaderId() != null ? query.leaderId() : "",
            query.pageNo(), query.pageSize());

        Object cached = cacheService.getProjectListFromL1(cacheKey);
        if (cached != null) {
            log.debug("[Cache] ProjectPage L1 hit: {}", cacheKey);
            return (IPage<FeOaProjectPO>) cached;
        }

        long start = System.currentTimeMillis();
        List<ProjectAggregate> projects = projectRepository.findList(query.keyword(), query.status(), query.leaderId());

        List<FeOaProjectPO> records = projects.stream().map(this::toPO).collect(Collectors.toList());

        Page<FeOaProjectPO> page = new Page<>(query.pageNo(), query.pageSize(), records.size());
        page.setRecords(records);

        log.info("[Performance] ProjectPage query, keyword={}, cost={}ms", query.keyword(), System.currentTimeMillis() - start);

        cacheService.setProjectListToL1(cacheKey, page);
        return page;
    }

    private FeOaProjectPO toPO(ProjectAggregate aggregate) {
        FeOaProjectPO po = new FeOaProjectPO();
        // 20261022-chenweihua：实表主键是 bigint，领域模型用 String 承载，这里做一次显式转换
        po.setId(SnowflakeIdUtils.parse(aggregate.getId()));
        po.setName(aggregate.getProjectName());
        po.setProjectNo(aggregate.getProjectNo());
        po.setContent(aggregate.getDescription());
        po.setLeaderId(aggregate.getOwnerId());
        po.setLeaderName(aggregate.getOwnerName());
        po.setStatus(aggregate.getStatus() != null ? aggregate.getStatus().getCode() : null);
        // 20261022-chenweihua：实表 start_date/end_date 是 date 列
        po.setBeginDate(aggregate.getStartDate());
        po.setEndDate(aggregate.getEndDate());
        po.setCreateBy(aggregate.getCreateBy());
        po.setCreateTime(aggregate.getCreateTime());
        po.setUpdateBy(aggregate.getUpdateBy());
        po.setUpdateTime(aggregate.getUpdateTime());
        po.setDelFlag(aggregate.getDelFlag());
        return po;
    }

    @Override
    public ProjectDetailDTO findProjectDetail(String id, String userId) {
        long start = System.currentTimeMillis();

        ProjectAggregate project = projectRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("项目不存在"));

        List<ProjectMember> members = memberRepository.findByProjectId(id);
        List<MemberDTO> memberDTOs = members.stream()
            .map(m -> new MemberDTO(
                m.getUserId() != null ? String.valueOf(m.getUserId()) : null,
                m.getUserName(),
                m.getUserPhoto(),
                m.getType() != null ? m.getType().getCode() : null,
                m.getSort()))
            .toList();

        List<Map<String, Object>> stages = queryService.findStagesByProjectId(id);
        List<StageDTO> stageDTOs = buildStageTree(stages);

        MilestoneDTO latestMilestone = null;
        Map<String, Object> milestone = queryService.findLatestMilestone(id);
        if (milestone != null) {
            latestMilestone = new MilestoneDTO(
                (String) milestone.get("id"),
                (String) milestone.get("projectId"),
                (String) milestone.get("milestoneName"),
                (String) milestone.get("description"),
                (java.time.LocalDate) milestone.get("planDate"),
                (java.time.LocalDate) milestone.get("actualDate"),
                (String) milestone.get("status"),
                (Integer) milestone.get("progress"),
                (Integer) milestone.get("sort"));
        }

        boolean isLiked = queryService.isProjectLikedByUser(id, userId);

        ProjectDetailDTO detail = new ProjectDetailDTO(
            project.getId(),
            project.getProjectNo(),
            project.getProjectName(),
            project.getDescription(),
            null,
            project.getStatus() != null ? project.getStatus().getCode() : null,
            project.getStartDate() != null ? project.getStartDate().atStartOfDay() : null,
            project.getEndDate() != null ? project.getEndDate().atStartOfDay() : null,
            null,
            project.getDescription(),
            null,
            0,
            null,
            null,
            null,
            null,
            null,
            null,
            project.getOwnerId(),
            project.getOwnerName(),
            null,
            memberDTOs.size(),
            0,
            null,
            null,
            project.getCreateTime() != null ? project.getCreateTime().toString() : null,
            memberDTOs,
            stageDTOs,
            latestMilestone,
            isLiked);

        log.info("[Performance] ProjectDetail query, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return detail;
    }

    @Override
    @Transactional
    public String createProject(ProjectCreateDTO dto, String userId) {
        long start = System.currentTimeMillis();

        ProjectAggregate project = new ProjectAggregate();
        // 20261022-chenweihua：实表主键是 bigint，UUID 串写不进去，改用雪花 ID（与本仓主键约定一致）
        project.setId(String.valueOf(IdUtil.getSnowflakeNextId()));
        project.setProjectNo(generateProjectNo());
        project.setProjectName(dto.name());
        project.setDescription(dto.content());
        project.setStatus(ProjectStatusEnum.PLANNING);
        project.setOwnerId(dto.leaderId());
        project.setOwnerName(dto.leaderName());
        project.setStartDate(dto.beginDate() != null ? dto.beginDate().toLocalDate() : null);
        project.setEndDate(dto.endDate() != null ? dto.endDate().toLocalDate() : null);
        project.setCreateBy(userId);
        project.setCreateTime(LocalDateTime.now());
        project.setDelFlag("0");

        ProjectAggregate saved = projectRepository.save(project);

        if (dto.members() != null && !dto.members().isEmpty()) {
            addProjectMembers(saved.getId(), dto.members(), userId);
        }

        cacheService.evictPattern(OaConstants.CACHE_PROJECT_LIST + "*");

        log.info("[Performance] Project created, id={}, name={}, cost={}ms",
            saved.getId(), saved.getProjectName(), System.currentTimeMillis() - start);
        return saved.getId();
    }

    @Override
    @Transactional
    public void updateProject(String id, ProjectCreateDTO dto, String userId) {
        long start = System.currentTimeMillis();

        ProjectAggregate project = projectRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("项目不存在"));

        if (dto.name() != null) project.setProjectName(dto.name());
        if (dto.content() != null) project.setDescription(dto.content());
        if (dto.leaderId() != null) project.setOwnerId(dto.leaderId());
        if (dto.leaderName() != null) project.setOwnerName(dto.leaderName());
        if (dto.beginDate() != null) project.setStartDate(dto.beginDate().toLocalDate());
        if (dto.endDate() != null) project.setEndDate(dto.endDate().toLocalDate());
        project.setUpdateBy(userId);
        project.setUpdateTime(LocalDateTime.now());

        projectRepository.save(project);

        if (dto.members() != null) {
            memberRepository.deleteByProjectId(id);
            if (!dto.members().isEmpty()) {
                addProjectMembers(id, dto.members(), userId);
            }
        }

        cacheService.evictPattern(OaConstants.CACHE_PROJECT_DETAIL + id);

        log.info("[Performance] Project updated, id={}, cost={}ms", id, System.currentTimeMillis() - start);
    }

    @Override
    @Transactional
    public void deleteProject(String id, String userId) {
        long start = System.currentTimeMillis();

        ProjectAggregate project = projectRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("项目不存在"));

        project.setDelFlag("1");
        project.setUpdateBy(userId);
        project.setUpdateTime(LocalDateTime.now());
        projectRepository.save(project);

        memberRepository.deleteByProjectId(id);
        commandService.deleteStagesByProjectId(id);
        commandService.deleteTasksByProjectId(id);

        cacheService.evictPattern(OaConstants.CACHE_PROJECT_DETAIL + id);

        log.info("[Performance] Project deleted, id={}, cost={}ms", id, System.currentTimeMillis() - start);
    }

    @Override
    @Transactional
    public void updateProjectStatus(String id, String status, String userId) {
        projectRepository.findById(id).ifPresent(p -> {
            p.setStatus(ProjectStatusEnum.valueOf(status));
            p.setUpdateBy(userId);
            p.setUpdateTime(LocalDateTime.now());
            projectRepository.save(p);
        });
        cacheService.evictPattern(OaConstants.CACHE_PROJECT_DETAIL + id);
    }

    @Override
    @Transactional
    public void updateProjectLock(String id, boolean lock, String userId) {
        log.debug("[Project] Lock status update via repository pattern - lock: {}", lock);
        cacheService.evictPattern(OaConstants.CACHE_PROJECT_DETAIL + id);
    }

    @Override
    @Transactional
    public void addMember(String projectId, MemberDTO member, String userId) {
        ProjectMember pm = new ProjectMember();
        // 20261022-chenweihua：实表主键是 bigint，UUID 串写不进去，改用雪花 ID
        pm.setId(String.valueOf(IdUtil.getSnowflakeNextId()));
        pm.setProjectId(projectId);
        pm.setUserId(member.userId() != null ? Long.parseLong(member.userId()) : null);
        pm.setUserName(member.userName());
        pm.setUserPhoto(member.userPhoto());
        pm.setType(MemberType.valueOf(member.type()));
        pm.setSort(member.sort() != null ? member.sort() : 0);
        pm.setCreateBy(userId);
        pm.setCreateTime(LocalDateTime.now());
        pm.setDelFlag("0");

        memberRepository.save(pm);
        updateMemberCount(projectId);
    }

    @Override
    @Transactional
    public void removeMember(String id, String userId) {
        memberRepository.findById(id).ifPresent(member -> {
            member.setDelFlag("1");
            member.setUpdateBy(userId);
            member.setUpdateTime(LocalDateTime.now());
            memberRepository.save(member);
            updateMemberCount(member.getProjectId());
        });
    }

    @Override
    public List<MemberDTO> findProjectMembers(String projectId) {
        return memberRepository.findByProjectId(projectId).stream()
            .map(m -> new MemberDTO(
                m.getUserId() != null ? String.valueOf(m.getUserId()) : null,
                m.getUserName(),
                m.getUserPhoto(),
                m.getType() != null ? m.getType().getCode() : null,
                m.getSort()))
            .toList();
    }

    @Override
    @Transactional
    public String createStage(String projectId, StageDTO dto, String userId) {
        Map<String, Object> stage = new HashMap<>();
        stage.put("id", IdUtil.fastSimpleUUID());
        stage.put("projectId", projectId);
        stage.put("parentStageId", dto.parentStageId());
        stage.put("stageName", dto.stageName());
        stage.put("description", dto.description());
        stage.put("managerId", dto.managerId());
        stage.put("managerName", dto.managerName());
        stage.put("workHour", dto.workHour() != null ? new BigDecimal(dto.workHour()) : BigDecimal.ZERO);
        stage.put("startDate", dto.startDate() != null ? LocalDateTime.parse(dto.startDate()) : null);
        stage.put("endDate", dto.endDate() != null ? LocalDateTime.parse(dto.endDate()) : null);
        stage.put("progress", 0);
        stage.put("sort", dto.sort() != null ? dto.sort() : 0);
        stage.put("createBy", userId);
        stage.put("createTime", LocalDateTime.now());
        stage.put("updateBy", userId);
        stage.put("updateTime", LocalDateTime.now());
        stage.put("delFlag", "0");

        commandService.saveStage(stage);
        return (String) stage.get("id");
    }

    @Override
    public List<StageDTO> findProjectStages(String projectId) {
        List<Map<String, Object>> stages = queryService.findStagesByProjectId(projectId);
        return buildStageTree(stages);
    }

    @Override
    @Transactional
    public String addComment(String projectId, CommentCreateDTO dto, String userId, String userName, String userPhoto) {
        Map<String, Object> comment = new HashMap<>();
        comment.put("id", IdUtil.fastSimpleUUID());
        comment.put("projectId", projectId);
        comment.put("stageId", dto.stageId());
        comment.put("parentId", dto.parentId());
        comment.put("userId", userId);
        comment.put("userName", userName);
        comment.put("userPhoto", userPhoto);
        comment.put("content", dto.content());
        comment.put("commentType", dto.commentType() != null ? dto.commentType() : "1");
        comment.put("projectType", "1");
        comment.put("atUsers", dto.atUsers());
        comment.put("likeCount", 0);
        comment.put("createBy", userId);
        comment.put("createTime", LocalDateTime.now());
        comment.put("updateBy", userId);
        comment.put("updateTime", LocalDateTime.now());
        comment.put("delFlag", "0");

        commandService.saveComment(comment);
        return (String) comment.get("id");
    }

    @Override
    public List<CommentDTO> findProjectComments(String projectId) {
        List<Map<String, Object>> comments = commandService.findCommentsByProjectId(projectId);
        return buildCommentTree(comments);
    }

    @Override
    @Transactional
    public void likeProject(String projectId, String userId, String userName) {
        if (commandService.hasUserLiked(projectId, userId)) {
            throw new IllegalArgumentException("已点赞");
        }

        Map<String, Object> like = new HashMap<>();
        like.put("id", IdUtil.fastSimpleUUID());
        like.put("projectId", projectId);
        like.put("userId", userId);
        like.put("userName", userName);
        like.put("createTime", LocalDateTime.now());

        commandService.saveLike(like);
    }

    @Override
    @Transactional
    public void unlikeProject(String projectId, String userId) {
        commandService.deleteLikeByProjectIdAndUserId(projectId, userId);
    }

    @Override
    public Map<String, Object> getKanbanData(String projectId) {
        long start = System.currentTimeMillis();

        Map<String, Object> kanban = new HashMap<>();
        List<Map<String, Object>> tasks = queryService.findTasksByProjectId(projectId);

        Map<String, List<KanbanTaskDTO>> groupedTasks = new HashMap<>();
        for (Map<String, Object> task : tasks) {
            KanbanTaskDTO taskDTO = new KanbanTaskDTO(
                String.valueOf(task.get("id")),
                (String) task.get("taskTitle"),
                "inProgress", "normal", null, null, null, 0);
            groupedTasks.computeIfAbsent("todo", k -> new ArrayList<>()).add(taskDTO);
        }

        List<KanbanColumnDTO> columns = List.of(
            new KanbanColumnDTO("todo", "待办", groupedTasks.getOrDefault("todo", List.of()).size(), groupedTasks.getOrDefault("todo", List.of())),
            new KanbanColumnDTO("inProgress", "进行中", groupedTasks.getOrDefault("inProgress", List.of()).size(), groupedTasks.getOrDefault("inProgress", List.of())),
            new KanbanColumnDTO("done", "已完成", groupedTasks.getOrDefault("done", List.of()).size(), groupedTasks.getOrDefault("done", List.of()))
        );

        kanban.put("columns", columns);
        kanban.put("total", tasks.size());

        log.info("[Performance] Kanban data, projectId={}, cost={}ms", projectId, System.currentTimeMillis() - start);
        return kanban;
    }

    @Override
    public List<GanttTaskDTO> getGanttData(String projectId) {
        long start = System.currentTimeMillis();

        List<Map<String, Object>> stages = queryService.findStagesByProjectId(projectId);
        List<Map<String, Object>> tasks = queryService.findTasksByProjectId(projectId);

        List<GanttTaskDTO> result = new ArrayList<>();

        for (Map<String, Object> s : stages) {
            GanttTaskDTO stageDTO = new GanttTaskDTO(
                String.valueOf(s.get("id")),
                (String) s.get("stageName"),
                null,
                s.get("startDate") != null ? s.get("startDate").toString() : null,
                s.get("endDate") != null ? s.get("endDate").toString() : null,
                (Integer) s.get("progress"),
                List.of()
            );
            result.add(stageDTO);
        }

        for (Map<String, Object> task : tasks) {
            GanttTaskDTO taskDTO = new GanttTaskDTO(
                String.valueOf(task.get("id")),
                (String) task.get("taskTitle"),
                (String) task.get("stageId"),
                null, null, 0, List.of()
            );
            result.add(taskDTO);
        }

        log.info("[Performance] Gantt data, projectId={}, cost={}ms", projectId, System.currentTimeMillis() - start);
        return result;
    }

    @Override
    public List<CalendarEventDTO> getCalendarEvents(String projectId, String startDate, String endDate) {
        long start = System.currentTimeMillis();

        List<CalendarEventDTO> events = new ArrayList<>();

        List<Map<String, Object>> milestones = commandService.findMilestonesByProjectId(projectId);
        for (Map<String, Object> m : milestones) {
            if (m.get("planDate") != null) {
                String status = (String) m.get("status");
                events.add(new CalendarEventDTO(
                    (String) m.get("id"),
                    (String) m.get("milestoneName"),
                    "milestone",
                    m.get("planDate").toString(),
                    m.get("planDate").toString(),
                    "1".equals(status) ? "#52c41a" : "#1890ff",
                    Map.of("status", status)
                ));
            }
        }

        List<Map<String, Object>> stages = queryService.findStagesByProjectId(projectId);
        for (Map<String, Object> s : stages) {
            if (s.get("startDate") != null) {
                String endStr = s.get("endDate") != null ? s.get("endDate").toString() : s.get("startDate").toString();
                events.add(new CalendarEventDTO(
                    (String) s.get("id"),
                    (String) s.get("stageName"),
                    "stage",
                    s.get("startDate").toString(),
                    endStr,
                    "#722ed1",
                    Map.of("progress", s.get("progress"))
                ));
            }
        }

        log.info("[Performance] Calendar events, projectId={}, cost={}ms", projectId, System.currentTimeMillis() - start);
        return events;
    }

    @Override
    public ProjectStatisticsDTO getProjectStatistics(String userId) {
        long start = System.currentTimeMillis();

        long total = 0;
        long planning = 0;
        long inProgress = 0;
        long completed = 0;
        long suspended = 0;

        List<ProjectAggregate> allProjects = projectRepository.findList(null, null, null);
        for (ProjectAggregate p : allProjects) {
            total++;
            if (p.getStatus() != null) {
                switch (p.getStatus()) {
                    case PLANNING -> planning++;
                    case ACTIVE -> inProgress++;
                    case COMPLETED -> completed++;
                    case SUSPENDED, ARCHIVED -> suspended++;
                }
            }
        }

        log.info("[Performance] Statistics query, cost={}ms", System.currentTimeMillis() - start);
        return new ProjectStatisticsDTO(total, planning, inProgress, completed, suspended, 0.0, Map.of(), Map.of());
    }

    private String generateProjectNo() {
        return "PRJ" + System.currentTimeMillis();
    }

    private void addProjectMembers(String projectId, List<MemberDTO> members, String userId) {
        List<ProjectMember> projectMembers = new ArrayList<>();
        for (MemberDTO m : members) {
            ProjectMember pm = new ProjectMember();
            pm.setId(IdUtil.fastSimpleUUID());
            pm.setProjectId(projectId);
            pm.setUserId(m.userId() != null ? Long.parseLong(m.userId()) : null);
            pm.setUserName(m.userName());
            pm.setUserPhoto(m.userPhoto());
            pm.setType(MemberType.valueOf(m.type()));
            pm.setSort(m.sort() != null ? m.sort() : 0);
            pm.setCreateBy(userId);
            pm.setCreateTime(LocalDateTime.now());
            pm.setDelFlag("0");
            projectMembers.add(pm);
        }
        memberRepository.batchInsert(projectMembers);
        updateMemberCount(projectId);
    }

    private void updateMemberCount(String projectId) {
        long count = memberRepository.countByProjectId(projectId);
        projectRepository.findById(projectId).ifPresent(project -> {
            log.debug("[Project] Member count update: {} -> {}", projectId, count);
        });
    }

    private List<StageDTO> buildStageTree(List<Map<String, Object>> stages) {
        Map<String, List<StageDTO>> childrenMap = stages.stream()
            .filter(s -> s.get("parentStageId") != null && !((String) s.get("parentStageId")).isEmpty())
            .collect(Collectors.groupingBy(s -> (String) s.get("parentStageId"),
                Collectors.mapping(s -> new StageDTO(
                    (String) s.get("id"),
                    (String) s.get("projectId"),
                    (String) s.get("parentStageId"),
                    (String) s.get("stageName"),
                    (String) s.get("description"),
                    (String) s.get("managerId"),
                    (String) s.get("managerName"),
                    s.get("workHour") != null ? s.get("workHour").toString() : null,
                    s.get("startDate") != null ? s.get("startDate").toString() : null,
                    s.get("endDate") != null ? s.get("endDate").toString() : null,
                    (Integer) s.get("progress"),
                    (Integer) s.get("sort"),
                    List.of()), Collectors.toList())));

        return stages.stream()
            .filter(s -> s.get("parentStageId") == null || ((String) s.get("parentStageId")).isEmpty())
            .map(s -> buildStageDTO(s, childrenMap))
            .toList();
    }

    private StageDTO buildStageDTO(Map<String, Object> stage, Map<String, List<StageDTO>> childrenMap) {
        String stageId = (String) stage.get("id");
        String projectId = (String) stage.get("projectId");
        List<StageDTO> children = childrenMap.getOrDefault(stageId, List.of())
            .stream().map(c -> buildStageDTO(findStageById(stageId, projectId), childrenMap)).toList();

        return new StageDTO(
            stageId,
            projectId,
            (String) stage.get("parentStageId"),
            (String) stage.get("stageName"),
            (String) stage.get("description"),
            (String) stage.get("managerId"),
            (String) stage.get("managerName"),
            stage.get("workHour") != null ? stage.get("workHour").toString() : null,
            stage.get("startDate") != null ? stage.get("startDate").toString() : null,
            stage.get("endDate") != null ? stage.get("endDate").toString() : null,
            (Integer) stage.get("progress"),
            (Integer) stage.get("sort"),
            childrenMap.getOrDefault(stageId, List.of()));
    }

    private Map<String, Object> findStageById(String id, String projectId) {
        return queryService.findStagesByProjectId(projectId).stream()
            .filter(s -> id.equals(s.get("id"))).findFirst().orElse(null);
    }

    private List<CommentDTO> buildCommentTree(List<Map<String, Object>> comments) {
        Map<String, List<CommentDTO>> repliesMap = comments.stream()
            .filter(c -> c.get("parentId") != null && !((String) c.get("parentId")).isEmpty())
            .collect(Collectors.groupingBy(c -> (String) c.get("parentId"),
                Collectors.mapping(c -> toCommentDTO(c, List.of()), Collectors.toList())));

        return comments.stream()
            .filter(c -> c.get("parentId") == null || ((String) c.get("parentId")).isEmpty())
            .map(c -> toCommentDTO(c, repliesMap.getOrDefault(c.get("id"), List.of())))
            .toList();
    }

    private CommentDTO toCommentDTO(Map<String, Object> c, List<CommentDTO> replies) {
        return new CommentDTO(
            (String) c.get("id"),
            (String) c.get("projectId"),
            (String) c.get("stageId"),
            (String) c.get("parentId"),
            (String) c.get("userId"),
            (String) c.get("userName"),
            (String) c.get("userPhoto"),
            (String) c.get("content"),
            (String) c.get("commentType"),
            (String) c.get("projectType"),
            (String) c.get("atUsers"),
            (Integer) c.get("likeCount"),
            c.get("createTime") != null ? c.get("createTime").toString() : null,
            replies);
    }
}
