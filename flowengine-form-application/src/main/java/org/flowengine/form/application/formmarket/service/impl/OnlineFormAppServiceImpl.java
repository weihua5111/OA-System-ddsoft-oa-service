package org.flowengine.form.application.formmarket.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.form.application.formmarket.dto.FormCommentCreateDTO;
import org.flowengine.form.application.formmarket.dto.FormCommentQueryDTO;
import org.flowengine.form.application.formmarket.dto.FormCommentVO;
import org.flowengine.form.application.formmarket.dto.FormStatsVO;
import org.flowengine.form.application.formmarket.dto.OnlineFormCategoryVO;
import org.flowengine.form.application.formmarket.dto.OnlineFormCreateDTO;
import org.flowengine.form.application.formmarket.dto.OnlineFormDesignDTO;
import org.flowengine.form.application.formmarket.dto.OnlineFormDesignVO;
import org.flowengine.form.application.formmarket.dto.OnlineFormDetailVO;
import org.flowengine.form.application.formmarket.dto.OnlineFormQueryDTO;
import org.flowengine.form.application.formmarket.dto.OnlineFormUpdateDTO;
import org.flowengine.form.application.formmarket.dto.OnlineFormVO;
import org.flowengine.form.application.formmarket.dto.ShareVO;
import org.flowengine.form.application.formmarket.service.IOnlineFormAppService;
import org.flowengine.form.domain.model.aggregate.FormComment;
import org.flowengine.form.domain.model.aggregate.OnlineForm;
import org.flowengine.form.domain.model.aggregate.OnlineFormCategory;
import org.flowengine.form.domain.repository.formmarket.FormCommentStorePort;
import org.flowengine.form.domain.repository.formmarket.OnlineFormCategoryStorePort;
import org.flowengine.form.domain.repository.formmarket.OnlineFormStorePort;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 在线表单应用服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OnlineFormAppServiceImpl implements IOnlineFormAppService {

    private final OnlineFormStorePort onlineFormMapper;
    private final FormCommentStorePort commentMapper;
    private final OnlineFormCategoryStorePort categoryMapper;

    @Override
    public Page<OnlineFormVO> getFormPage(OnlineFormQueryDTO query) {
        Page<OnlineForm> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<OnlineForm> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OnlineForm::getStatus, "active")
            .orderByDesc(OnlineForm::getUpdateTime);

        if (query.getCategoryId() != null) {
            wrapper.eq(OnlineForm::getCategoryId, query.getCategoryId());
        }
        if (query.getStatus() != null) {
            wrapper.eq(OnlineForm::getPublishStatus, query.getStatus());
        }

        Page<OnlineForm> result = onlineFormMapper.selectPage(page, wrapper);
        Page<OnlineFormVO> voPage = new Page<>();
        BeanUtils.copyProperties(result, voPage);
        voPage.setRecords(result.getRecords().stream()
            .map(this::convertToVO)
            .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public OnlineFormDetailVO getFormDetail(String id) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        OnlineFormDetailVO vo = new OnlineFormDetailVO();
        BeanUtils.copyProperties(form, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createForm(OnlineFormCreateDTO dto) {
        OnlineForm form = new OnlineForm();
        BeanUtils.copyProperties(dto, form);
        form.setId(generateId());
        form.setStatus("active");
        form.setPublishStatus("draft");
        form.setCreateBy(SecurityContext.getCurrentUsername());
        form.setCreateTime(LocalDateTime.now());
        form.setUpdateTime(LocalDateTime.now());
        form.setViewCount(0);
        form.setSubmitCount(0);

        onlineFormMapper.insert(form);
        return form.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateForm(String id, OnlineFormUpdateDTO dto) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        BeanUtils.copyProperties(dto, form);
        form.setUpdateTime(LocalDateTime.now());
        onlineFormMapper.updateById(form);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteForm(String id) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        form.setStatus("deleted");
        onlineFormMapper.updateById(form);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishForm(String id) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        form.setPublishStatus("published");
        form.setPublishTime(LocalDateTime.now());
        form.setUpdateTime(LocalDateTime.now());
        onlineFormMapper.updateById(form);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unpublishForm(String id) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        form.setPublishStatus("offline");
        form.setUpdateTime(LocalDateTime.now());
        onlineFormMapper.updateById(form);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String copyForm(String id) {
        OnlineForm original = onlineFormMapper.selectById(id);
        if (original == null) {
            throw new ServiceException("表单不存在");
        }

        OnlineForm copy = new OnlineForm();
        BeanUtils.copyProperties(original, copy);
        copy.setId(generateId());
        copy.setName(original.getName() + "_副本");
        copy.setCreateBy(SecurityContext.getCurrentUsername());
        copy.setCreateTime(LocalDateTime.now());
        copy.setUpdateTime(LocalDateTime.now());
        copy.setViewCount(0);
        copy.setSubmitCount(0);
        copy.setPublishStatus("draft");
        copy.setPublishTime(null);

        onlineFormMapper.insert(copy);
        return copy.getId();
    }

    @Override
    public ShareVO shareForm(String id) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        ShareVO vo = new ShareVO();
        vo.setFormId(id);
        vo.setShareToken(UUID.randomUUID().toString().replace("-", ""));
        vo.setShareUrl("/form/fill/" + id);
        vo.setExpireTime(LocalDateTime.now().plusDays(7));
        return vo;
    }

    @Override
    public Page<FormCommentVO> getCommentPage(String formId, FormCommentQueryDTO query) {
        Page<FormComment> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<FormComment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FormComment::getFormId, formId)
            .eq(FormComment::getStatus, "active")
            .orderByDesc(FormComment::getCreateTime);

        Page<FormComment> result = commentMapper.selectPage(page, wrapper);
        Page<FormCommentVO> voPage = new Page<>();
        BeanUtils.copyProperties(result, voPage);
        voPage.setRecords(result.getRecords().stream()
            .map(this::convertCommentToVO)
            .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addComment(String formId, FormCommentCreateDTO dto) {
        FormComment comment = new FormComment();
        BeanUtils.copyProperties(dto, comment);
        comment.setId(generateId());
        comment.setFormId(formId);
        comment.setUserId(SecurityContext.getCurrentUserId());
        comment.setUserName(SecurityContext.getCurrentUsername());
        comment.setStatus("active");
        comment.setCreateTime(LocalDateTime.now());

        commentMapper.insert(comment);
    }

    @Override
    public Page<OnlineFormVO> getMyFormPage(OnlineFormQueryDTO query) {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) {
            return new Page<>();
        }

        Page<OnlineForm> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<OnlineForm> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OnlineForm::getCreateBy, SecurityContext.getCurrentUsername())
            .ne(OnlineForm::getStatus, "deleted")
            .orderByDesc(OnlineForm::getUpdateTime);

        Page<OnlineForm> result = onlineFormMapper.selectPage(page, wrapper);
        Page<OnlineFormVO> voPage = new Page<>();
        BeanUtils.copyProperties(result, voPage);
        voPage.setRecords(result.getRecords().stream()
            .map(this::convertToVO)
            .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveFormDesign(String id, OnlineFormDesignDTO dto) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        form.setDesignContent(dto.getDesignContent());
        form.setSchemaContent(dto.getSchemaContent());
        form.setUpdateTime(LocalDateTime.now());
        onlineFormMapper.updateById(form);
    }

    @Override
    public OnlineFormDesignVO getFormDesign(String id) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        OnlineFormDesignVO vo = new OnlineFormDesignVO();
        vo.setFormId(id);
        vo.setDesignContent(form.getDesignContent());
        vo.setSchemaContent(form.getSchemaContent());
        return vo;
    }

    @Override
    public FormStatsVO getFormStats(String id) {
        OnlineForm form = onlineFormMapper.selectById(id);
        if (form == null) {
            throw new ServiceException("表单不存在");
        }

        FormStatsVO vo = new FormStatsVO();
        vo.setFormId(id);
        vo.setViewCount(form.getViewCount());
        vo.setSubmitCount(form.getSubmitCount());
        vo.setConversionRate(form.getViewCount() > 0
            ? (double) form.getSubmitCount() / form.getViewCount() * 100
            : 0);
        return vo;
    }

    @Override
    public List<OnlineFormCategoryVO> getCategoryList() {
        List<OnlineFormCategory> categories = categoryMapper.selectList(
            new LambdaQueryWrapper<OnlineFormCategory>()
                .orderByAsc(OnlineFormCategory::getSort)
                .orderByAsc(OnlineFormCategory::getCreateTime));

        return categories.stream()
            .map(category -> {
                OnlineFormCategoryVO vo = new OnlineFormCategoryVO();
                BeanUtils.copyProperties(category, vo);
                return vo;
            })
            .collect(Collectors.toList());
    }

    private OnlineFormVO convertToVO(OnlineForm form) {
        OnlineFormVO vo = new OnlineFormVO();
        BeanUtils.copyProperties(form, vo);
        return vo;
    }

    private FormCommentVO convertCommentToVO(FormComment comment) {
        FormCommentVO vo = new FormCommentVO();
        BeanUtils.copyProperties(comment, vo);
        return vo;
    }

    private String generateId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
