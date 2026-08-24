package org.flowengine.form.application.formmarket.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.form.application.formmarket.dto.FormTemplateCreateDTO;
import org.flowengine.form.application.formmarket.dto.FormTemplateDetailVO;
import org.flowengine.form.application.formmarket.dto.FormTemplateQueryDTO;
import org.flowengine.form.application.formmarket.dto.FormTemplateUpdateDTO;
import org.flowengine.form.application.formmarket.dto.FormTemplateVO;
import org.flowengine.form.application.formmarket.dto.TemplateCategoryVO;

import java.util.List;

/**
 * 表单模板应用服务接口。
 */
public interface IFormTemplateAppService {

    Page<FormTemplateVO> getTemplatePage(FormTemplateQueryDTO query);

    FormTemplateDetailVO getTemplateDetail(String id);

    String createTemplate(FormTemplateCreateDTO dto);

    void updateTemplate(String id, FormTemplateUpdateDTO dto);

    void deleteTemplate(String id);

    void publishTemplate(String id);

    Page<FormTemplateVO> getMyTemplatePage(FormTemplateQueryDTO query);

    Page<FormTemplateVO> getPublicTemplatePage(FormTemplateQueryDTO query);

    void favoriteTemplate(String id);

    void unfavoriteTemplate(String id);

    Page<FormTemplateVO> getFavoriteTemplatePage(FormTemplateQueryDTO query);

    List<TemplateCategoryVO> getCategoryList();

    String useTemplate(String id);

    List<FormTemplateVO> getRecommendTemplates(Integer limit);

    String copyTemplate(String id);
}
