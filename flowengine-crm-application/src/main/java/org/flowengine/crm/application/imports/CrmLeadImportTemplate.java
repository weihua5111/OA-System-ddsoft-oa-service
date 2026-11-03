package org.flowengine.crm.application.imports;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.LeadCmd;
import org.flowengine.crm.application.service.LeadApplicationService;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.enums.CrmImportModuleEnum;
import org.flowengine.crm.domain.enums.CustomerLevelEnum;
import org.flowengine.crm.domain.enums.LeadStatusEnum;
import org.flowengine.crm.domain.imports.CrmImportColumn;
import org.flowengine.crm.domain.imports.CrmImportError;
import org.flowengine.crm.domain.imports.CrmImportRowResult;
import org.flowengine.crm.domain.imports.CrmImportTemplate;
import org.flowengine.crm.domain.repository.FeCrmLeadRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 线索导入模板（BP-06）。
 *
 * <p>20261102-chenweihua：表头按线索域的字段排。
 *
 * <p><b>判重口径</b>：线索的业务身份是**线索名称**（{@code assertLeadNameUnique}），
 * 所以同名线索 ⇒ 更新那一条（warning 提醒）；
 * 而**联系电话**是线索的唯一约束之一，
 * 同一个号码挂在两条线索上等于把同一个自然人算成两个商机 ⇒ 别的线索已占用时该行不入库（error）。
 *
 * <p><b>「线索状态」留空时新建给「新线索」、更新不改</b> ——
 * 拿默认值去覆盖会把「已转客户」的线索退回「新线索」，
 * 而线索的转换痕迹（converted_customer_id / convert_time）只在转客户那一步写过，
 * 状态被改回去之后痕迹就自相矛盾了。
 */
@Component("crmLeadImportTemplate")
@RequiredArgsConstructor
@Slf4j
public class CrmLeadImportTemplate implements CrmImportTemplate {

    /** 表头 */
    public static final String H_LEAD_NAME = "线索名称";
    public static final String H_CUSTOMER_NAME = "客户名称";
    public static final String H_SOURCE = "线索来源";
    public static final String H_STATUS = "线索状态";
    public static final String H_LEVEL = "线索星级";
    public static final String H_INDUSTRY = "所属行业";
    public static final String H_CONTACT_NAME = "联系人姓名";
    public static final String H_CONTACT_PHONE = "联系电话";
    public static final String H_CONTACT_EMAIL = "邮箱";
    public static final String H_CITY = "所在城市";
    public static final String H_POSITION = "联系人职务";
    public static final String H_REMARK = "备注信息";

    /** 业务字段名 */
    private static final String F_LEAD_NAME = "leadName";
    private static final String F_CUSTOMER_NAME = "customerName";
    private static final String F_SOURCE = "source";
    private static final String F_STATUS = "status";
    private static final String F_LEVEL = "level";
    private static final String F_INDUSTRY = "industry";
    private static final String F_CONTACT_NAME = "contactName";
    private static final String F_CONTACT_PHONE = "contactPhone";
    private static final String F_CONTACT_EMAIL = "contactEmail";
    private static final String F_CITY = "city";
    private static final String F_POSITION = "position";
    private static final String F_REMARK = "remark";

    /** 中国大陆手机号 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    /** 邮箱 */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    /** 线索来源 code（与前端 CRM_CUSTOMER_SOURCE_LABEL 一致） */
    private static final List<String> SOURCES = List.of("exhibition", "referral", "online", "phone", "visit", "other");

    /** 列定义：顺序即模板顺序 */
    private static final List<CrmImportColumn> COLUMNS = List.of(
            CrmImportColumn.required(H_LEAD_NAME, F_LEAD_NAME),
            CrmImportColumn.optional(H_CUSTOMER_NAME, F_CUSTOMER_NAME),
            CrmImportColumn.optional(H_SOURCE, F_SOURCE),
            CrmImportColumn.optional(H_STATUS, F_STATUS),
            CrmImportColumn.optional(H_LEVEL, F_LEVEL),
            CrmImportColumn.optional(H_INDUSTRY, F_INDUSTRY),
            CrmImportColumn.optional(H_CONTACT_NAME, F_CONTACT_NAME),
            CrmImportColumn.optional(H_CONTACT_PHONE, F_CONTACT_PHONE),
            CrmImportColumn.optional(H_CONTACT_EMAIL, F_CONTACT_EMAIL),
            CrmImportColumn.optional(H_CITY, F_CITY),
            CrmImportColumn.optional(H_POSITION, F_POSITION),
            CrmImportColumn.optional(H_REMARK, F_REMARK)
    );

    private final FeCrmLeadRepository leadRepository;
    /** 20261102-chenweihua：新建 / 修改线索走应用服务，与手工新建共用同一套默认值与审计口径 */
    private final LeadApplicationService leadApplicationService;

    @Override
    public String templateKey() {
        return CrmImportModuleEnum.LEAD.getCode();
    }

    @Override
    public String templateName() {
        return "线索数据导入模板";
    }

    @Override
    public List<CrmImportColumn> columns() {
        return COLUMNS;
    }

    @Override
    public List<String> tips() {
        return List.of(
                "导入过程中如发现同名线索，且对该线索数据有更新权限，则更新这条线索数据",
                "「联系电话」已被其他线索占用时，该行不会导入 —— 同一个号码挂在两条线索上等于把同一个人算成两个商机");
    }

    @Override
    public List<CrmImportError> validate(int row, List<String> values) {
        List<CrmImportError> errors = new ArrayList<>();
        String leadName = value(values, F_LEAD_NAME);
        String source = value(values, F_SOURCE);
        String status = value(values, F_STATUS);
        String level = value(values, F_LEVEL);
        String phone = value(values, F_CONTACT_PHONE);
        String email = value(values, F_CONTACT_EMAIL);

        FeCrmLead exist = null;
        if (StringUtils.isBlank(leadName)) {
            errors.add(CrmImportError.missing(row, F_LEAD_NAME, "【" + H_LEAD_NAME + "】字段不能为空"));
        } else {
            exist = findByLeadName(leadName);
            if (exist != null) {
                errors.add(CrmImportError.conflict(row, F_LEAD_NAME,
                        "已存在名称为【" + leadName + "】的线索，如果继续导入将会更新这条线索的数据"));
            }
        }

        if (StringUtils.isNotBlank(source) && !isSource(source)) {
            errors.add(CrmImportError.invalid(row, F_SOURCE,
                    "【" + H_SOURCE + "】取值非法：" + source + "（应为 展会获取 / 转介绍 / 在线获取 / 电话获取 / 到访 / 其它）"));
        }
        if (StringUtils.isNotBlank(status) && !isStatus(status)) {
            errors.add(CrmImportError.invalid(row, F_STATUS,
                    "【" + H_STATUS + "】取值非法：" + status + "（应为 新线索 / 跟进中 / 已转客户 / 无效线索）"));
        }
        if (StringUtils.isNotBlank(level) && !isLevel(level)) {
            errors.add(CrmImportError.invalid(row, F_LEVEL,
                    "【" + H_LEVEL + "】取值非法：" + level + "（应为 1 ~ 5）"));
        }
        if (StringUtils.isNotBlank(phone) && !PHONE_PATTERN.matcher(phone).matches()) {
            errors.add(CrmImportError.invalid(row, F_CONTACT_PHONE, "【" + H_CONTACT_PHONE + "】字段格式不正确"));
        }
        if (StringUtils.isNotBlank(email) && !EMAIL_PATTERN.matcher(email).matches()) {
            errors.add(CrmImportError.invalid(row, F_CONTACT_EMAIL, "【" + H_CONTACT_EMAIL + "】字段格式不正确"));
        }

        // 联系电话已被**别的**线索占用：新建与更新都会撞唯一约束 ⇒ 该行导不进去
        if (StringUtils.isNotBlank(phone) && PHONE_PATTERN.matcher(phone).matches()) {
            Long excludeId = exist == null ? null : exist.getId();
            if (leadRepository.countByContactPhone(phone, excludeId) > 0) {
                errors.add(CrmImportError.blocked(row, F_CONTACT_PHONE,
                        "【" + H_CONTACT_PHONE + "】已关联其他线索，该行不会导入"));
            }
        }
        if (StringUtils.isNotBlank(email) && EMAIL_PATTERN.matcher(email).matches()) {
            Long excludeId = exist == null ? null : exist.getId();
            if (leadRepository.countByContactEmail(email, excludeId) > 0) {
                errors.add(CrmImportError.blocked(row, F_CONTACT_EMAIL,
                        "【" + H_CONTACT_EMAIL + "】已关联其他线索，该行不会导入"));
            }
        }
        return errors;
    }

    @Override
    public CrmImportRowResult persist(int row, List<String> values) {
        String leadName = value(values, F_LEAD_NAME);
        if (StringUtils.isBlank(leadName)) {
            return CrmImportRowResult.fail("【" + H_LEAD_NAME + "】字段不能为空");
        }
        FeCrmLead exist = findByLeadName(leadName);
        boolean creating = exist == null;

        LeadCmd cmd = new LeadCmd();
        cmd.setLeadName(leadName);
        cmd.setCustomerName(value(values, F_CUSTOMER_NAME));
        cmd.setIndustry(value(values, F_INDUSTRY));
        cmd.setContactName(value(values, F_CONTACT_NAME));
        cmd.setContactPhone(value(values, F_CONTACT_PHONE));
        cmd.setContactEmail(value(values, F_CONTACT_EMAIL));
        cmd.setCity(value(values, F_CITY));
        cmd.setPosition(value(values, F_POSITION));
        cmd.setRemark(value(values, F_REMARK));
        // 20261102-chenweihua：留空的列在**更新时不覆盖** ——
        // 拿默认值去覆盖会把「已转客户」的线索退回「新线索」。
        cmd.setSource(resolveSource(value(values, F_SOURCE), creating));
        cmd.setStatus(resolveStatus(value(values, F_STATUS), creating));
        cmd.setLevel(resolveLevel(value(values, F_LEVEL), creating));

        try {
            // 20261102-chenweihua：**复用线索应用服务的新建/修改**，
            // 不自己拼实体 —— 线索编号、归属、建档流水这些口径必须与手工新建一致。
            if (creating) {
                leadApplicationService.create(cmd);
            } else {
                cmd.setId(exist.getId());
                leadApplicationService.update(cmd);
            }
        } catch (Exception e) {
            return CrmImportRowResult.fail("写入失败：" + rootMessage(e));
        }
        return CrmImportRowResult.ok();
    }

    /** 按线索名称查已有线索（导入判重用） */
    private FeCrmLead findByLeadName(String leadName) {
        if (StringUtils.isBlank(leadName)) {
            return null;
        }
        return leadRepository.selectByLeadName(leadName);
    }

    /** 线索来源取值 */
    private String resolveSource(String value, boolean creating) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        if (SOURCES.contains(value)) {
            return value;
        }
        if ("展会获取".equals(value) || "展会".equals(value)) {
            return "exhibition";
        }
        if ("转介绍".equals(value)) {
            return "referral";
        }
        if ("在线获取".equals(value) || "线上获取".equals(value) || "网络".equals(value)) {
            return "online";
        }
        if ("电话获取".equals(value) || "电话".equals(value)) {
            return "phone";
        }
        if ("到访".equals(value) || "上门".equals(value)) {
            return "visit";
        }
        if ("其它".equals(value) || "其他".equals(value)) {
            return "other";
        }
        return null;
    }

    /** 线索状态取值 */
    private String resolveStatus(String value, boolean creating) {
        if (StringUtils.isBlank(value)) {
            return creating ? LeadStatusEnum.NEW.getCode() : null;
        }
        if (LeadStatusEnum.ofCode(value) != null) {
            return value;
        }
        if ("新线索".equals(value) || "新".equals(value)) {
            return LeadStatusEnum.NEW.getCode();
        }
        if ("跟进中".equals(value)) {
            return LeadStatusEnum.FOLLOWING.getCode();
        }
        if ("已转客户".equals(value) || "转客户".equals(value)) {
            return LeadStatusEnum.CONVERTED.getCode();
        }
        if ("无效线索".equals(value) || "无效".equals(value)) {
            return LeadStatusEnum.INVALID.getCode();
        }
        return creating ? LeadStatusEnum.NEW.getCode() : null;
    }

    /** 线索星级取值 */
    private Integer resolveLevel(String value, boolean creating) {
        if (StringUtils.isBlank(value)) {
            return creating ? CustomerLevelEnum.LEVEL_3.getCode() : null;
        }
        if (isLevel(value)) {
            return Integer.valueOf(value);
        }
        if ("一星".equals(value)) {
            return CustomerLevelEnum.LEVEL_1.getCode();
        }
        if ("二星".equals(value)) {
            return CustomerLevelEnum.LEVEL_2.getCode();
        }
        if ("四星".equals(value)) {
            return CustomerLevelEnum.LEVEL_4.getCode();
        }
        if ("五星".equals(value)) {
            return CustomerLevelEnum.LEVEL_5.getCode();
        }
        return creating ? CustomerLevelEnum.LEVEL_3.getCode() : null;
    }

    /** 线索来源是否合法 */
    private boolean isSource(String value) {
        return SOURCES.contains(value)
                || "展会获取".equals(value) || "展会".equals(value)
                || "转介绍".equals(value)
                || "在线获取".equals(value) || "线上获取".equals(value) || "网络".equals(value)
                || "电话获取".equals(value) || "电话".equals(value)
                || "到访".equals(value) || "上门".equals(value)
                || "其它".equals(value) || "其他".equals(value);
    }

    /** 线索状态是否合法 */
    private boolean isStatus(String value) {
        return LeadStatusEnum.ofCode(value) != null
                || "新线索".equals(value) || "新".equals(value)
                || "跟进中".equals(value)
                || "已转客户".equals(value) || "转客户".equals(value)
                || "无效线索".equals(value) || "无效".equals(value);
    }

    /** 星级是否合法 */
    private boolean isLevel(String value) {
        try {
            return CustomerLevelEnum.isValid(Integer.valueOf(value));
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 按业务字段名取值 */
    private String value(List<String> values, String field) {
        int index = indexOfField(field);
        if (index < 0 || index >= values.size()) {
            return null;
        }
        return values.get(index);
    }

    /** 业务字段名 → 列下标 */
    private int indexOfField(String field) {
        List<CrmImportColumn> columns = columns();
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).field().equals(field)) {
                return i;
            }
        }
        return -1;
    }

    /** 取异常根因信息 */
    private String rootMessage(Exception e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return message == null ? cause.getClass().getSimpleName() : message;
    }
}
