package org.flowengine.crm.application.imports;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.application.cmd.ContactCmd;
import org.flowengine.crm.application.service.ContactApplicationService;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.enums.CrmImportModuleEnum;
import org.flowengine.crm.domain.imports.CrmImportColumn;
import org.flowengine.crm.domain.imports.CrmImportError;
import org.flowengine.crm.domain.imports.CrmImportRowResult;
import org.flowengine.crm.domain.imports.CrmImportTemplate;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 联系人导入模板（BP-06）。
 *
 * <p>20261102-chenweihua：表头按**联系人域的字段**排（原型只有一个共享的《批量导入》面板，
 * 每个域的列由本域实体决定）。
 *
 * <p><b>判重口径与客户模板不同</b>：联系人的业务身份是**手机号**，不是姓名 ——
 * 同名不同人太常见（张三同名一大把），按姓名判重会把两个不同的人合成一个。
 * 所以这里的规则是：
 * <ul>
 *   <li>手机号命中已有联系人，且**属于同一个客户** ⇒ 更新那一条（warning 提醒）；</li>
 *   <li>手机号命中已有联系人，但**属于别的客户** ⇒ 该行不入库（error）——
 *       否则一次导入就能把别人的联系人挂到另一个客户名下。</li>
 * </ul>
 *
 * <p><b>「所属客户」必填</b>：联系人是客户的附属，没有归属客户的联系人在
 * 客户详情、跟进、合并客户这几条路径上都没有位置。
 */
@Component("crmContactImportTemplate")
@RequiredArgsConstructor
@Slf4j
public class CrmContactImportTemplate implements CrmImportTemplate {

    /** 表头 */
    public static final String H_CONTACT_NAME = "联系人姓名";
    public static final String H_GENDER = "性别";
    public static final String H_PHONE = "手机号";
    public static final String H_TEL = "座机";
    public static final String H_EMAIL = "邮箱";
    public static final String H_WECHAT = "微信";
    public static final String H_QQ = "QQ";
    public static final String H_CUSTOMER_NAME = "所属客户";
    public static final String H_POSITION = "部门职务";
    public static final String H_ROLE = "角色";
    public static final String H_BIRTHDAY = "生日";
    public static final String H_REMARK = "备注信息";

    /** 业务字段名 */
    private static final String F_CONTACT_NAME = "contactName";
    private static final String F_GENDER = "gender";
    private static final String F_PHONE = "phone";
    private static final String F_TEL = "tel";
    private static final String F_EMAIL = "email";
    private static final String F_WECHAT = "wechat";
    private static final String F_QQ = "qq";
    private static final String F_CUSTOMER_NAME = "customerName";
    private static final String F_POSITION = "position";
    private static final String F_ROLE = "role";
    private static final String F_BIRTHDAY = "birthday";
    private static final String F_REMARK = "remark";

    /** 中国大陆手机号 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    /** 邮箱 */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    /** 生日格式：yyyy-MM-dd */
    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    /** 性别 code → 中文（与前端 CRM_GENDER_LABEL 一致） */
    private static final String GENDER_MALE = "male";
    private static final String GENDER_FEMALE = "female";
    private static final String GENDER_UNKNOWN = "unknown";

    /** 角色 code → 中文（与前端 CRM_LEAD_ROLE_LABEL 不是同一套，联系人是 4 值） */
    private static final String ROLE_DECISION = "decision";
    private static final String ROLE_INFLUENCER = "influencer";
    private static final String ROLE_USER = "user";
    private static final String ROLE_INFORMER = "informer";

    /** 列定义：顺序即模板顺序 */
    private static final List<CrmImportColumn> COLUMNS = List.of(
            CrmImportColumn.required(H_CONTACT_NAME, F_CONTACT_NAME),
            CrmImportColumn.optional(H_GENDER, F_GENDER),
            CrmImportColumn.optional(H_PHONE, F_PHONE),
            CrmImportColumn.optional(H_TEL, F_TEL),
            CrmImportColumn.optional(H_EMAIL, F_EMAIL),
            CrmImportColumn.optional(H_WECHAT, F_WECHAT),
            CrmImportColumn.optional(H_QQ, F_QQ),
            CrmImportColumn.required(H_CUSTOMER_NAME, F_CUSTOMER_NAME),
            CrmImportColumn.optional(H_POSITION, F_POSITION),
            CrmImportColumn.optional(H_ROLE, F_ROLE),
            CrmImportColumn.optional(H_BIRTHDAY, F_BIRTHDAY),
            CrmImportColumn.optional(H_REMARK, F_REMARK)
    );

    private final FeCrmContactRepository contactRepository;
    private final FeCrmCustomerRepository customerRepository;
    /** 20261102-chenweihua：新建 / 修改联系人走应用服务，与手工新建共用同一套默认值与审计口径 */
    private final ContactApplicationService contactApplicationService;

    @Override
    public String templateKey() {
        return CrmImportModuleEnum.CONTACT.getCode();
    }

    @Override
    public String templateName() {
        return "联系人数据导入模板";
    }

    @Override
    public List<CrmImportColumn> columns() {
        return COLUMNS;
    }

    @Override
    public List<String> tips() {
        return List.of(
                "导入过程中如发现手机号相同的联系人，且该联系人属于同一个客户，则更新这条联系人",
                "手机号相同但属于**其他客户**的联系人不会更新，该行不导入 —— 需要先在联系人列表中处理",
                "「所属客户」必须填写库里已存在的客户名称，不存在时该行不导入");
    }

    @Override
    public List<CrmImportError> validate(int row, List<String> values) {
        List<CrmImportError> errors = new ArrayList<>();
        String contactName = value(values, F_CONTACT_NAME);
        String customerName = value(values, F_CUSTOMER_NAME);
        String gender = value(values, F_GENDER);
        String role = value(values, F_ROLE);
        String phone = value(values, F_PHONE);
        String email = value(values, F_EMAIL);
        String birthday = value(values, F_BIRTHDAY);

        if (StringUtils.isBlank(contactName)) {
            errors.add(CrmImportError.missing(row, F_CONTACT_NAME, "【" + H_CONTACT_NAME + "】字段不能为空"));
        }

        FeCrmCustomer customer = null;
        if (StringUtils.isBlank(customerName)) {
            errors.add(CrmImportError.missing(row, F_CUSTOMER_NAME, "【" + H_CUSTOMER_NAME + "】字段不能为空"));
        } else {
            customer = customerRepository.selectByCustomerName(customerName);
            if (customer == null) {
                errors.add(CrmImportError.invalid(row, F_CUSTOMER_NAME,
                        "【" + H_CUSTOMER_NAME + "】不存在：" + customerName));
            }
        }

        if (StringUtils.isNotBlank(gender) && !isGender(gender)) {
            errors.add(CrmImportError.invalid(row, F_GENDER,
                    "【" + H_GENDER + "】取值非法：" + gender + "（应为 男 / 女 / 未知）"));
        }
        if (StringUtils.isNotBlank(role) && !isRole(role)) {
            errors.add(CrmImportError.invalid(row, F_ROLE,
                    "【" + H_ROLE + "】取值非法：" + role + "（应为 决策人 / 意见影响人 / 使用者 / 知情者）"));
        }
        if (StringUtils.isNotBlank(phone) && !PHONE_PATTERN.matcher(phone).matches()) {
            errors.add(CrmImportError.invalid(row, F_PHONE, "【" + H_PHONE + "】字段格式不正确"));
        }
        if (StringUtils.isNotBlank(email) && !EMAIL_PATTERN.matcher(email).matches()) {
            errors.add(CrmImportError.invalid(row, F_EMAIL, "【" + H_EMAIL + "】字段格式不正确"));
        }
        if (StringUtils.isNotBlank(birthday) && !isDate(birthday)) {
            errors.add(CrmImportError.invalid(row, F_BIRTHDAY,
                    "【" + H_BIRTHDAY + "】格式不正确：" + birthday + "（应为 yyyy-MM-dd）"));
        }

        // 手机号判重：同客户 ⇒ 更新（提醒）；别的客户 ⇒ 导不进去（致命）
        if (StringUtils.isNotBlank(phone) && PHONE_PATTERN.matcher(phone).matches()) {
            FeCrmContact exist = contactRepository.selectByPhone(phone);
            if (exist != null) {
                boolean sameCustomer = customer != null && exist.getCustomerId() != null
                        && exist.getCustomerId().equals(customer.getId());
                if (sameCustomer) {
                    errors.add(CrmImportError.conflict(row, F_PHONE,
                            "已存在手机号为【" + phone + "】的联系人，如果继续导入将会更新这条联系人的数据"));
                } else {
                    errors.add(CrmImportError.blocked(row, F_PHONE,
                            "【" + H_PHONE + "】已关联其他客户的联系人（" + exist.getCustomerName() + "），该行不会导入"));
                }
            }
        }
        // 邮箱 / 微信已被**别人**占用：新建与更新都会撞唯一约束
        if (StringUtils.isNotBlank(email) && EMAIL_PATTERN.matcher(email).matches()
                && contactRepository.countByEmail(email, null) > 0) {
            errors.add(CrmImportError.blocked(row, F_EMAIL, "【" + H_EMAIL + "】已关联其他联系人，该行不会导入"));
        }
        if (StringUtils.isNotBlank(value(values, F_WECHAT))
                && contactRepository.countByWechat(value(values, F_WECHAT), null) > 0) {
            errors.add(CrmImportError.blocked(row, F_WECHAT, "【" + H_WECHAT + "】已关联其他联系人，该行不会导入"));
        }
        return errors;
    }

    @Override
    public CrmImportRowResult persist(int row, List<String> values) {
        String contactName = value(values, F_CONTACT_NAME);
        if (StringUtils.isBlank(contactName)) {
            // validate 阶段已经报过缺失，这里不该走到；真走到了说明校验与入库口径脱节了
            return CrmImportRowResult.fail("【" + H_CONTACT_NAME + "】字段不能为空");
        }
        String customerName = value(values, F_CUSTOMER_NAME);
        FeCrmCustomer customer = customerRepository.selectByCustomerName(customerName);
        if (customer == null) {
            return CrmImportRowResult.fail("【" + H_CUSTOMER_NAME + "】不存在：" + customerName);
        }

        ContactCmd cmd = new ContactCmd();
        cmd.setContactName(contactName);
        cmd.setCustomerId(customer.getId());
        cmd.setPosition(value(values, F_POSITION));
        cmd.setRole(resolveRole(value(values, F_ROLE)));
        cmd.setPhone(value(values, F_PHONE));
        cmd.setTel(value(values, F_TEL));
        cmd.setEmail(value(values, F_EMAIL));
        cmd.setWechat(value(values, F_WECHAT));
        cmd.setQq(value(values, F_QQ));
        cmd.setRemark(value(values, F_REMARK));
        cmd.setBirthday(parseDate(value(values, F_BIRTHDAY)));

        try {
            // 20261102-chenweihua：**复用联系人应用服务的新建/修改**，
            // 不自己拼实体 —— 联系人编号、归属人、建档流水这些口径必须与手工新建一致。
            FeCrmContact exist = contactRepository.selectByPhone(cmd.getPhone());
            boolean creating = exist == null;
            // 20261102-chenweihua：留空的列在**更新时不覆盖**（与客户模板同一条纪律）——
            // 拿「未知」去覆盖别人填好的性别，比不改更糟。
            cmd.setGender(resolveGender(value(values, F_GENDER), creating));
            if (creating) {
                contactApplicationService.create(cmd);
            } else {
                cmd.setId(exist.getId());
                contactApplicationService.update(cmd);
            }
        } catch (Exception e) {
            return CrmImportRowResult.fail("写入失败：" + rootMessage(e));
        }
        return CrmImportRowResult.ok();
    }

    /**
     * 性别取值：认中文与英文码。
     *
     * <p>20261102-chenweihua：留空时**新建给「未知」、更新给 null** ——
     * 更新给 null 是「这一列不改」，给「未知」是把别人填好的性别抹掉。
     */
    private String resolveGender(String value, boolean creating) {
        if (StringUtils.isBlank(value)) {
            return creating ? GENDER_UNKNOWN : null;
        }
        if (GENDER_MALE.equals(value) || GENDER_FEMALE.equals(value) || GENDER_UNKNOWN.equals(value)) {
            return value;
        }
        if ("男".equals(value)) {
            return GENDER_MALE;
        }
        if ("女".equals(value)) {
            return GENDER_FEMALE;
        }
        if ("未知".equals(value)) {
            return GENDER_UNKNOWN;
        }
        return creating ? GENDER_UNKNOWN : null;
    }

    /** 角色取值 */
    private String resolveRole(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        if (ROLE_DECISION.equals(value) || ROLE_INFLUENCER.equals(value)
                || ROLE_USER.equals(value) || ROLE_INFORMER.equals(value)) {
            return value;
        }
        if ("决策人".equals(value)) {
            return ROLE_DECISION;
        }
        if ("意见影响人".equals(value) || "影响人".equals(value)) {
            return ROLE_INFLUENCER;
        }
        if ("使用者".equals(value) || "使用人".equals(value)) {
            return ROLE_USER;
        }
        if ("知情者".equals(value)) {
            return ROLE_INFORMER;
        }
        return null;
    }

    /** 性别是否合法 */
    private boolean isGender(String value) {
        return GENDER_MALE.equals(value) || GENDER_FEMALE.equals(value) || GENDER_UNKNOWN.equals(value)
                || "男".equals(value) || "女".equals(value) || "未知".equals(value);
    }

    /** 角色是否合法 */
    private boolean isRole(String value) {
        return ROLE_DECISION.equals(value) || ROLE_INFLUENCER.equals(value)
                || ROLE_USER.equals(value) || ROLE_INFORMER.equals(value)
                || "决策人".equals(value) || "意见影响人".equals(value) || "影响人".equals(value)
                || "使用者".equals(value) || "使用人".equals(value) || "知情者".equals(value);
    }

    /**
     * 日期文本 → LocalDate；格式不对返回 null（validate 阶段已报错）。
     *
     * <p>20261102-chenweihua：**这里不能反过来调 isDate** ——
     * isDate 调 parseDate、parseDate 又调 isDate 就是无限递归，
     * 碰到一个填了生日的行就直接 StackOverflowError（预览接口 500）。
     */
    private LocalDate parseDate(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String text = value.trim();
        if (!DATE_PATTERN.matcher(text).matches()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** 是否 yyyy-MM-dd 且是真实日期 */
    private boolean isDate(String value) {
        return parseDate(value) != null;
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
