package org.flowengine.form.application.formmarket.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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

import java.util.List;

/**
 * 在线表单应用服务接口。
 */
public interface IOnlineFormAppService {

    Page<OnlineFormVO> getFormPage(OnlineFormQueryDTO query);

    OnlineFormDetailVO getFormDetail(String id);

    String createForm(OnlineFormCreateDTO dto);

    void updateForm(String id, OnlineFormUpdateDTO dto);

    void deleteForm(String id);

    void publishForm(String id);

    void unpublishForm(String id);

    String copyForm(String id);

    ShareVO shareForm(String id);

    Page<FormCommentVO> getCommentPage(String formId, FormCommentQueryDTO query);

    void addComment(String formId, FormCommentCreateDTO dto);

    Page<OnlineFormVO> getMyFormPage(OnlineFormQueryDTO query);

    void saveFormDesign(String id, OnlineFormDesignDTO dto);

    OnlineFormDesignVO getFormDesign(String id);

    FormStatsVO getFormStats(String id);

    List<OnlineFormCategoryVO> getCategoryList();
}
