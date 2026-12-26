package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.CsaItem;
import org.flowengine.audit.domain.model.entity.CsaQuestion;
import org.flowengine.audit.domain.model.entity.CsaResponse;
import org.flowengine.audit.domain.model.entity.CsaScheme;
import org.flowengine.audit.domain.model.entity.CsaTask;
import org.flowengine.audit.domain.model.query.CsaSchemeQuery;
import org.flowengine.audit.domain.model.query.CsaTaskQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.CsaRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaItemDO;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaQuestionDO;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaResponseDO;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaSchemeDO;
import org.flowengine.audit.infrastructure.dataobject.AuditCsaTaskDO;
import org.flowengine.audit.infrastructure.mapper.AuditCsaItemMapper;
import org.flowengine.audit.infrastructure.mapper.AuditCsaQuestionMapper;
import org.flowengine.audit.infrastructure.mapper.AuditCsaResponseMapper;
import org.flowengine.audit.infrastructure.mapper.AuditCsaSchemeMapper;
import org.flowengine.audit.infrastructure.mapper.AuditCsaTaskMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** CSA 聚合仓储实现。 */
@Repository("csaRepositoryImpl")
@RequiredArgsConstructor
public class CsaRepositoryImpl implements CsaRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditCsaSchemeMapper schemeMapper;
    private final AuditCsaQuestionMapper questionMapper;
    private final AuditCsaTaskMapper taskMapper;
    private final AuditCsaResponseMapper responseMapper;
    private final AuditCsaItemMapper itemMapper;

    // ==================== 方案 ====================

    @Override
    public PageData<CsaScheme> pageScheme(CsaSchemeQuery query) {
        LambdaQueryWrapper<AuditCsaSchemeDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditCsaSchemeDO::getIsDeleted, 0);
        if (hasText(query.getStatus())) {
            qw.eq(AuditCsaSchemeDO::getStatus, query.getStatus());
        }
        if (query.getAssessYear() != null) {
            qw.eq(AuditCsaSchemeDO::getAssessYear, query.getAssessYear());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditCsaSchemeDO::getCode, kw).or()
                    .like(AuditCsaSchemeDO::getName, kw).or().like(AuditCsaSchemeDO::getScope, kw));
        }
        qw.orderByDesc(AuditCsaSchemeDO::getAssessYear).orderByAsc(AuditCsaSchemeDO::getCode);
        Page<AuditCsaSchemeDO> page = schemeMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<CsaScheme> rows = page.getRecords().stream().map(CsaRepositoryImpl::toScheme).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public CsaScheme findSchemeById(String id) {
        return toSchemeOrNull(schemeMapper.selectOne(Wrappers.<AuditCsaSchemeDO>lambdaQuery()
                .eq(AuditCsaSchemeDO::getId, id).eq(AuditCsaSchemeDO::getIsDeleted, 0)));
    }

    @Override
    public CsaScheme findSchemeByCode(String code) {
        return toSchemeOrNull(schemeMapper.selectOne(Wrappers.<AuditCsaSchemeDO>lambdaQuery()
                .eq(AuditCsaSchemeDO::getCode, code).eq(AuditCsaSchemeDO::getIsDeleted, 0)));
    }

    @Override
    public void insertScheme(CsaScheme scheme) {
        AuditCsaSchemeDO row = new AuditCsaSchemeDO();
        BeanUtils.copyProperties(scheme, row);
        row.setIsDeleted(0);
        schemeMapper.insert(row);
    }

    @Override
    public void updateScheme(CsaScheme scheme) {
        AuditCsaSchemeDO row = new AuditCsaSchemeDO();
        BeanUtils.copyProperties(scheme, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((scheme.getVersion() == null ? 1 : scheme.getVersion()) + 1);
        schemeMapper.updateById(row);
    }

    @Override
    public void softDeleteScheme(String id) {
        schemeMapper.update(null, Wrappers.<AuditCsaSchemeDO>lambdaUpdate()
                .set(AuditCsaSchemeDO::getIsDeleted, 1).set(AuditCsaSchemeDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditCsaSchemeDO::getId, id).eq(AuditCsaSchemeDO::getIsDeleted, 0));
    }

    // ==================== 题目 ====================

    @Override
    public List<CsaQuestion> listQuestions(String schemeId) {
        return questionMapper.selectList(Wrappers.<AuditCsaQuestionDO>lambdaQuery()
                .eq(AuditCsaQuestionDO::getSchemeId, schemeId)
                .eq(AuditCsaQuestionDO::getIsDeleted, 0)
                .orderByAsc(AuditCsaQuestionDO::getSort).orderByAsc(AuditCsaQuestionDO::getCode))
                .stream().map(CsaRepositoryImpl::toQuestion).toList();
    }

    @Override
    public CsaQuestion findQuestionById(String id) {
        AuditCsaQuestionDO row = questionMapper.selectOne(Wrappers.<AuditCsaQuestionDO>lambdaQuery()
                .eq(AuditCsaQuestionDO::getId, id).eq(AuditCsaQuestionDO::getIsDeleted, 0));
        return row == null ? null : toQuestion(row);
    }

    @Override
    public void insertQuestion(CsaQuestion question) {
        AuditCsaQuestionDO row = new AuditCsaQuestionDO();
        BeanUtils.copyProperties(question, row);
        row.setIsDeleted(0);
        questionMapper.insert(row);
    }

    @Override
    public void updateQuestion(CsaQuestion question) {
        AuditCsaQuestionDO row = new AuditCsaQuestionDO();
        BeanUtils.copyProperties(question, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((question.getVersion() == null ? 1 : question.getVersion()) + 1);
        questionMapper.updateById(row);
    }

    @Override
    public void softDeleteQuestion(String id) {
        questionMapper.update(null, Wrappers.<AuditCsaQuestionDO>lambdaUpdate()
                .set(AuditCsaQuestionDO::getIsDeleted, 1).set(AuditCsaQuestionDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditCsaQuestionDO::getId, id).eq(AuditCsaQuestionDO::getIsDeleted, 0));
    }

    @Override
    public void deleteQuestionsByScheme(String schemeId) {
        questionMapper.update(null, Wrappers.<AuditCsaQuestionDO>lambdaUpdate()
                .set(AuditCsaQuestionDO::getIsDeleted, 1).set(AuditCsaQuestionDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditCsaQuestionDO::getSchemeId, schemeId).eq(AuditCsaQuestionDO::getIsDeleted, 0));
    }

    // ==================== 任务 ====================

    @Override
    public PageData<CsaTask> pageTask(CsaTaskQuery query) {
        LambdaQueryWrapper<AuditCsaTaskDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditCsaTaskDO::getIsDeleted, 0);
        if (hasText(query.getSchemeId())) {
            qw.eq(AuditCsaTaskDO::getSchemeId, query.getSchemeId());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditCsaTaskDO::getStatus, query.getStatus());
        }
        if (hasText(query.getRespondentId())) {
            qw.eq(AuditCsaTaskDO::getRespondentId, query.getRespondentId());
        }
        if (hasText(query.getRespondentOrgName())) {
            qw.like(AuditCsaTaskDO::getRespondentOrgName, query.getRespondentOrgName().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditCsaTaskDO::getTaskNo, kw).or().like(AuditCsaTaskDO::getControlName, kw)
                    .or().like(AuditCsaTaskDO::getProcessName, kw));
        }
        qw.orderByAsc(AuditCsaTaskDO::getTaskNo);
        Page<AuditCsaTaskDO> page = taskMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<CsaTask> rows = page.getRecords().stream().map(CsaRepositoryImpl::toTask).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public CsaTask findTaskById(String id) {
        AuditCsaTaskDO row = taskMapper.selectOne(Wrappers.<AuditCsaTaskDO>lambdaQuery()
                .eq(AuditCsaTaskDO::getId, id).eq(AuditCsaTaskDO::getIsDeleted, 0));
        return row == null ? null : toTask(row);
    }

    @Override
    public List<CsaTask> listTasks(String schemeId) {
        return taskMapper.selectList(Wrappers.<AuditCsaTaskDO>lambdaQuery()
                .eq(AuditCsaTaskDO::getSchemeId, schemeId)
                .eq(AuditCsaTaskDO::getIsDeleted, 0)
                .orderByAsc(AuditCsaTaskDO::getTaskNo))
                .stream().map(CsaRepositoryImpl::toTask).toList();
    }

    @Override
    public void insertTask(CsaTask task) {
        AuditCsaTaskDO row = new AuditCsaTaskDO();
        BeanUtils.copyProperties(task, row);
        row.setIsDeleted(0);
        taskMapper.insert(row);
    }

    @Override
    public void updateTask(CsaTask task) {
        AuditCsaTaskDO row = new AuditCsaTaskDO();
        BeanUtils.copyProperties(task, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((task.getVersion() == null ? 1 : task.getVersion()) + 1);
        taskMapper.updateById(row);
    }

    @Override
    public void softDeleteTask(String id) {
        taskMapper.update(null, Wrappers.<AuditCsaTaskDO>lambdaUpdate()
                .set(AuditCsaTaskDO::getIsDeleted, 1).set(AuditCsaTaskDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditCsaTaskDO::getId, id).eq(AuditCsaTaskDO::getIsDeleted, 0));
    }

    // ==================== 响应 ====================

    @Override
    public List<CsaResponse> listResponses(String taskId) {
        return responseMapper.selectList(Wrappers.<AuditCsaResponseDO>lambdaQuery()
                .eq(AuditCsaResponseDO::getTaskId, taskId)
                .eq(AuditCsaResponseDO::getIsDeleted, 0)
                .orderByAsc(AuditCsaResponseDO::getQuestionId))
                .stream().map(CsaRepositoryImpl::toResponse).toList();
    }

    @Override
    public List<CsaResponse> listResponsesByScheme(String schemeId) {
        return responseMapper.selectList(Wrappers.<AuditCsaResponseDO>lambdaQuery()
                .eq(AuditCsaResponseDO::getSchemeId, schemeId)
                .eq(AuditCsaResponseDO::getIsDeleted, 0))
                .stream().map(CsaRepositoryImpl::toResponse).toList();
    }

    @Override
    public CsaResponse findResponseByTaskAndQuestion(String taskId, String questionId) {
        AuditCsaResponseDO row = responseMapper.selectOne(Wrappers.<AuditCsaResponseDO>lambdaQuery()
                .eq(AuditCsaResponseDO::getTaskId, taskId)
                .eq(AuditCsaResponseDO::getQuestionId, questionId)
                .eq(AuditCsaResponseDO::getIsDeleted, 0));
        return row == null ? null : toResponse(row);
    }

    @Override
    public void insertResponse(CsaResponse response) {
        AuditCsaResponseDO row = new AuditCsaResponseDO();
        BeanUtils.copyProperties(response, row);
        row.setIsDeleted(0);
        responseMapper.insert(row);
    }

    @Override
    public void updateResponse(CsaResponse response) {
        AuditCsaResponseDO row = new AuditCsaResponseDO();
        BeanUtils.copyProperties(response, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((response.getVersion() == null ? 1 : response.getVersion()) + 1);
        responseMapper.updateById(row);
    }

    @Override
    public void deleteResponsesByTask(String taskId) {
        responseMapper.update(null, Wrappers.<AuditCsaResponseDO>lambdaUpdate()
                .set(AuditCsaResponseDO::getIsDeleted, 1).set(AuditCsaResponseDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditCsaResponseDO::getTaskId, taskId).eq(AuditCsaResponseDO::getIsDeleted, 0));
    }

    // ==================== 缺陷候选 ====================

    @Override
    public List<CsaItem> listItems(String schemeId) {
        return itemMapper.selectList(Wrappers.<AuditCsaItemDO>lambdaQuery()
                .eq(AuditCsaItemDO::getSchemeId, schemeId)
                .eq(AuditCsaItemDO::getIsDeleted, 0)
                .orderByDesc(AuditCsaItemDO::getCreatedAt))
                .stream().map(CsaRepositoryImpl::toItem).toList();
    }

    @Override
    public List<CsaItem> listItemCandidates(String status) {
        LambdaQueryWrapper<AuditCsaItemDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditCsaItemDO::getIsDeleted, 0);
        if (hasText(status)) {
            qw.eq(AuditCsaItemDO::getStatus, status);
        } else {
            qw.eq(AuditCsaItemDO::getStatus, "PENDING_DEFICIENCY");
        }
        return itemMapper.selectList(qw.orderByDesc(AuditCsaItemDO::getCreatedAt))
                .stream().map(CsaRepositoryImpl::toItem).toList();
    }

    @Override
    public CsaItem findItemById(String id) {
        AuditCsaItemDO row = itemMapper.selectOne(Wrappers.<AuditCsaItemDO>lambdaQuery()
                .eq(AuditCsaItemDO::getId, id).eq(AuditCsaItemDO::getIsDeleted, 0));
        return row == null ? null : toItem(row);
    }

    @Override
    public void insertItem(CsaItem item) {
        AuditCsaItemDO row = new AuditCsaItemDO();
        BeanUtils.copyProperties(item, row);
        row.setIsDeleted(0);
        itemMapper.insert(row);
    }

    @Override
    public void updateItem(CsaItem item) {
        AuditCsaItemDO row = new AuditCsaItemDO();
        BeanUtils.copyProperties(item, row);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((item.getVersion() == null ? 1 : item.getVersion()) + 1);
        itemMapper.updateById(row);
    }

    // ==================== 转换 ====================

    private static int pageNum(Integer value) {
        return value == null || value < 1 ? 1 : value;
    }

    private static int pageSize(Integer value) {
        if (value == null || value < 1) {
            return 20;
        }
        return Math.min(value, MAX_PAGE_SIZE);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static CsaScheme toSchemeOrNull(AuditCsaSchemeDO row) {
        return row == null ? null : toScheme(row);
    }

    private static CsaScheme toScheme(AuditCsaSchemeDO row) {
        CsaScheme entity = new CsaScheme();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static CsaQuestion toQuestion(AuditCsaQuestionDO row) {
        CsaQuestion entity = new CsaQuestion();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static CsaTask toTask(AuditCsaTaskDO row) {
        CsaTask entity = new CsaTask();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static CsaResponse toResponse(AuditCsaResponseDO row) {
        CsaResponse entity = new CsaResponse();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static CsaItem toItem(AuditCsaItemDO row) {
        CsaItem entity = new CsaItem();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
